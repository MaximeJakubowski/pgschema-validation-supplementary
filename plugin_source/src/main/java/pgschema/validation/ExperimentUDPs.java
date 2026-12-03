package pgschema.validation;

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import apoc.util.CompressionAlgo;
import apoc.util.FileUtils;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.neo4j.graphdb.Node;
import org.neo4j.graphdb.Relationship;
import org.neo4j.graphdb.ResourceIterable;
import org.neo4j.graphdb.ResourceIterator;
import org.neo4j.graphdb.Transaction;
import org.neo4j.graphdb.security.URLAccessChecker;
import org.neo4j.procedure.*;
import pgschema.validation.matching.EdgeMatchingStrategyFactory;
import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.NodeMatchingStrategyFactory;
import pgschema.validation.matching.NodeTypeMatchingStrategy;
import pgschema.validation.parser.SchemaReader;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Schema;
import pgschema.validation.schema.SimpleEdge;
import pgschema.validation.schema.SimpleNode;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class ExperimentUDPs {
    @Context
    public Transaction tx;
    @Context
    public URLAccessChecker urlAccessChecker;

    // Used to force compiler to not optimize repeat loop calls while measuring time
    private static volatile int blackhole;

    // Number of nodes and of edges matched (untimed) before per-element timing
    // starts, so that the matching code is JIT-compiled before it is measured
    private static final int WARMUP_ELEMENTS = 10_000;

    @Procedure(name = "pgschema.experiments.findTyping", mode = Mode.READ)
    @Description("Finds a typing for all nodes and edges in the database according to the given PG-Schema.\n" +
            "Reports all nodes/edges for which no typing could be found. " +
            "The following are the implementation strategies:" +
            "'AUTOMATON', 'SAT', 'ILP', 'BRUTEFORCE'")
    public Stream<NodeOrEdgeMatchResult> findTyping(
            @Name("schemaFilename") String schemaFilename,
            @Name(value = "strategy", defaultValue = "AUTOMATON") String strategyName,
            @Name(value = "reportTyped", defaultValue = "true") boolean reportTyped) {
        try (BufferedReader reader = new BufferedReader(
                FileUtils.readerFor(schemaFilename, String.valueOf(CompressionAlgo.NONE), urlAccessChecker))) {
            // Read and parse the schema
            String schemaText = reader
                    .lines()
                    .collect(Collectors.joining(System.lineSeparator()));
            return findTypingInline(schemaText, strategyName, reportTyped);

        } catch (IOException e) {
            throw new RuntimeException("Error reading schema file: " + schemaFilename, e);
        }
    }

    @Procedure(name = "pgschema.experiments.findTypingInline", mode = Mode.READ)
    @Description("Finds a typing for all nodes and edges in the database according to the given PG-Schema.\n" +
            "Reports all nodes/edges for which no typing could be found. " +
            "The following are the implementation strategies:" +
            "'AUTOMATON', 'SAT', 'ILP', 'BRUTEFORCE'")
    public Stream<NodeOrEdgeMatchResult> findTypingInline(
            @Name("schemaText") String schemaText,
            @Name(value = "strategy", defaultValue = "AUTOMATON") String strategyName,
            @Name(value = "reportTyped", defaultValue = "true") boolean reportTyped) {
        Schema parsedSchema;
        try {
            parsedSchema = SchemaReader.fromString(schemaText);
        } catch (Exception e) {
            throw new RuntimeException("Could not parse schema: " + e);
        }

        try {
            Set<NodeType> nodeTypes = parsedSchema.nodeTypes();
            Set<EdgeType> edgeTypes = parsedSchema.edgeTypes();

            NodeTypeMatchingStrategy nodeTypeStrategy = NodeMatchingStrategyFactory
                    .fromString(strategyName)
                    .getStrategy();
            EdgeTypeMatchingStrategy edgeTypeStrategy = EdgeMatchingStrategyFactory
                    .fromString(strategyName)
                    .getStrategy();
            var preparedNodeTypeStrategy = nodeTypeStrategy.prepareMatcher(nodeTypes);
            var preparedEdgeTypeStrategy = edgeTypeStrategy.prepareMatcher(edgeTypes);

            var nodeTypingResult = tx.getAllNodes().stream().map(
                    node -> {
                        var simpleNode = SimpleNode.of(node);

                        return new NodeMatchResult(
                                node,
                                preparedNodeTypeStrategy.apply(simpleNode).map(NodeType::name).toList());

                    });
            if (!reportTyped) {
                nodeTypingResult = nodeTypingResult.filter(n -> n.node != null && n.matchedNodeTypes.isEmpty());
            }
            Stream<NodeOrEdgeMatchResult> finalNodeTypingResult = nodeTypingResult
                    .map(NodeOrEdgeMatchResult::fromNodeMatchResult);

            var edgeTypingResult = tx.getAllRelationships().stream().map(
                    edge -> {
                        var simpleEdge = SimpleEdge.of(edge);

                        return new EdgeMatchResult(
                                edge,
                                preparedEdgeTypeStrategy.apply(simpleEdge).map(EdgeType::name).toList());

                    });
            if (!reportTyped) {
                edgeTypingResult = edgeTypingResult.filter(e -> e.edge != null && e.matchedEdgeTypes.isEmpty());
            }
            Stream<NodeOrEdgeMatchResult> finalEdgeTypingResult = edgeTypingResult
                    .map(NodeOrEdgeMatchResult::fromEdgeMatchResult);

            return Stream.concat(finalNodeTypingResult, finalEdgeTypingResult);
        } catch (Exception e) {
            throw new RuntimeException("Error while validating...");
        }
    }

    @Procedure(name = "pgschema.experiments.timedFindTyping", mode = Mode.READ)
    @Description("Measures the time validation needs to type all objects.\n" +
            "Reports the number of objects, and the time it took to time them. " +
            "The following are the implementation strategies:" +
            "'AUTOMATON', 'SAT', 'ILP', 'BRUTEFORCE'")
    public Stream<TimingResult> timedFindTyping(
            @Name("schemaFilename") String schemaFilename,
            @Name(value = "strategy", defaultValue = "AUTOMATON") String strategyName,
            @Name(value = "repeat", defaultValue = "5") String repeat,
            @Name(value = "reportTyped", defaultValue = "true") boolean reportTyped) {

        // How often the UDP is executed, we take an average of all executions
        int repeatInt = Integer.parseInt(repeat);

        // Untimed warm-up pass: JIT-compiles the parsing, construction and matching
        // code and loads the store into the page cache, so the timed passes below
        // (and the element count) do not pay for a cold start. The same pass counts
        // the typed results.
        long numberOfTypedResults;
        try (Stream<NodeOrEdgeMatchResult> result = findTyping(schemaFilename, strategyName, reportTyped)) {
            numberOfTypedResults = result.filter(
                    match -> !match.matchedTypes.isEmpty())
                    .count();
        }

        // Control: count all graph elements, loading them all in memory
        long startTime = System.nanoTime();
        long numberOfNodes = 0;
        try (ResourceIterable<Node> allNodes = tx.getAllNodes()) {
            for (Node node : allNodes) {
                // Trivial check: Ensure it has an ID
                // This forces the record to be "touched" in memory
                if (!node.getElementId().isEmpty()) {
                    numberOfNodes++;
                }
            }
        }
        long numberOfEdges = 0;
        try (ResourceIterable<Relationship> allRels = tx.getAllRelationships()) {
            for (Relationship rel : allRels) {
                // Trivial check: Ensure it has an ID
                if (!rel.getElementId().isEmpty()) {
                    numberOfEdges++;
                }
            }
        }
        long numberOfElements = numberOfEdges + numberOfNodes;
        long endTime = System.nanoTime();
        long timeGraphElementCount = endTime - startTime;

        // Time the UDP call itself: reading and parsing the schema, and preparing the
        // matcher (for AUTOMATON this is the automaton construction). The returned
        // stream is lazy, so no element is validated yet.
        long timeCallUDP = 0;

        // Time the counting of the results of the UDP call. We then know it has to
        // compute the results.
        long timeCountUDPResults = 0;

        long numberOfCheckedElements = 0;
        for (int i = 0; i < repeatInt; i++) {
            startTime = System.nanoTime();
            Stream<NodeOrEdgeMatchResult> result = findTyping(schemaFilename, strategyName, reportTyped);
            endTime = System.nanoTime();
            timeCallUDP += (endTime - startTime);

            startTime = System.nanoTime();
            numberOfCheckedElements += result.count(); // useless but forces resultCounting
            endTime = System.nanoTime();
            timeCountUDPResults += (endTime - startTime);

            // Release the node/relationship cursors outside the timed region
            result.close();
        }

        // Take the average
        timeCallUDP = timeCallUDP / repeatInt;
        timeCountUDPResults = timeCountUDPResults / repeatInt;
        numberOfCheckedElements = numberOfCheckedElements / repeatInt;

        TimingResult timingResult = new TimingResult(
                repeat,
                strategyName,
                numberOfElements,
                numberOfCheckedElements,
                numberOfTypedResults,
                timeGraphElementCount,
                timeCallUDP,
                timeCountUDPResults);

        return Stream.of(timingResult);
    }

    @Procedure(name = "pgschema.experiments.profileFindTyping", mode = Mode.READ)
    @Description("Measures the time validation needs to type each individual object.\n" +
            "Reports detailed timing statistics\n" +
            "(count, min, max, mean, median, standard deviation, q1, q3, p99 and sample times) per entity type.\n" +
            "The timeout argument is measured in seconds, defaults to -1 (no timeout).\n" +
            "The following are the implementation strategies:" +
            "'AUTOMATON', 'SAT', 'ILP', 'BRUTEFORCE'")
    public Stream<ValidationTimingResult> profileFindTyping(
            @Name("schemaFilename") String schemaFilename,
            @Name(value = "strategy", defaultValue = "AUTOMATON") String strategyName,
            @Name(value = "sampleSize", defaultValue = "1000") long sampleSize,
            @Name(value = "timeout", defaultValue = "-1") long timeout) {
        String schemaText;
        try (BufferedReader reader = new BufferedReader(
                FileUtils.readerFor(schemaFilename, String.valueOf(CompressionAlgo.NONE), urlAccessChecker))) {
            schemaText = reader
                    .lines()
                    .collect(Collectors.joining(System.lineSeparator()));
        } catch (IOException e) {
            throw new RuntimeException("Error reading schema file: " + schemaFilename, e);
        }

        Schema parsedSchema;
        try {
            parsedSchema = SchemaReader.fromString(schemaText);
        } catch (Exception e) {
            throw new RuntimeException("Could not parse schema: " + e);
        }

        Set<NodeType> nodeTypes = parsedSchema.nodeTypes();
        Set<EdgeType> edgeTypes = parsedSchema.edgeTypes();

        NodeTypeMatchingStrategy nodeTypeStrategy = NodeMatchingStrategyFactory
                .fromString(strategyName)
                .getStrategy();
        EdgeTypeMatchingStrategy edgeTypeStrategy = EdgeMatchingStrategyFactory
                .fromString(strategyName)
                .getStrategy();
        var preparedNodeTypeStrategy = nodeTypeStrategy.prepareMatcher(nodeTypes);
        var preparedEdgeTypeStrategy = edgeTypeStrategy.prepareMatcher(edgeTypes);

        warmUpMatchers(preparedNodeTypeStrategy, preparedEdgeTypeStrategy);

        var nodesTimings = new DescriptiveStatistics();
        var edgesTimings = new DescriptiveStatistics();

        long globalStartNanos = System.nanoTime();
        long timeoutNanos = timeout == -1 ? Long.MAX_VALUE : TimeUnit.SECONDS.toNanos(timeout);

        try (ResourceIterator<Node> nodes = tx.getAllNodes().iterator()) {
            while (nodes.hasNext()) {
                if ((System.nanoTime() - globalStartNanos) >= timeoutNanos)
                    break;

                Node node = nodes.next();
                var simpleNode = SimpleNode.of(node);

                long start = System.nanoTime();
                var result = preparedNodeTypeStrategy.apply(simpleNode).toList();
                long end = System.nanoTime();
                blackhole += result.size();

                nodesTimings.addValue(end - start);
            }
        }

        try (ResourceIterator<Relationship> edges = tx.getAllRelationships().iterator()) {
            while (edges.hasNext()) {
                if ((System.nanoTime() - globalStartNanos) >= timeoutNanos)
                    break;

                Relationship edge = edges.next();
                var simpleEdge = SimpleEdge.of(edge);

                long start = System.nanoTime();
                var result = preparedEdgeTypeStrategy.apply(simpleEdge).toList();
                long end = System.nanoTime();
                blackhole += result.size();

                edgesTimings.addValue(end - start);
            }
        }

        var nodesMetrics = new EntityMetrics(
                nodesTimings.getN(),
                nodesTimings.getMin(),
                nodesTimings.getMax(),
                nodesTimings.getMean(),
                nodesTimings.getPercentile(50),
                nodesTimings.getStandardDeviation(),
                nodesTimings.getPercentile(25),
                nodesTimings.getPercentile(75),
                nodesTimings.getPercentile(99),
                extractSample(nodesTimings, sampleSize));
        var edgesMetrics = new EntityMetrics(
                edgesTimings.getN(),
                edgesTimings.getMin(),
                edgesTimings.getMax(),
                edgesTimings.getMean(),
                edgesTimings.getPercentile(50),
                edgesTimings.getStandardDeviation(),
                edgesTimings.getPercentile(25),
                edgesTimings.getPercentile(75),
                edgesTimings.getPercentile(99),
                extractSample(edgesTimings, sampleSize));
        return Stream.of(new ValidationTimingResult(nodesMetrics.toMap(), edgesMetrics.toMap()));
    }

    @Procedure(name = "pgschema.experiments.timedPerElementFindTyping", mode = Mode.READ)
    @Description("Reports individual timings alongside node/edge ID,\n" +
            "boolean flag if it is an edge and validation result.\n" +
            "The timeout argument is measured in seconds, defaults to -1 (no timeout).\n" +
            "The following are the implementation strategies:" +
            "'AUTOMATON', 'SAT', 'ILP', 'BRUTEFORCE'")
    public Stream<RawTiming> timedPerElementFindTyping(
            @Name("schemaFilename") String schemaFilename,
            @Name(value = "strategy", defaultValue = "AUTOMATON") String strategyName,
            @Name(value = "repeat", defaultValue = "5") String repeat,
            @Name(value = "p", defaultValue = "1.0") double p,
            @Name(value = "timeout", defaultValue = "-1") long timeout) {
        if (p < 0.0 || p > 1.0)
            throw new IllegalArgumentException("Error: probability 'p' must be between 0.0 and 1.0");

        int repeatInt = Integer.parseInt(repeat);

        String schemaText;
        try (BufferedReader reader = new BufferedReader(
                FileUtils.readerFor(schemaFilename, String.valueOf(CompressionAlgo.NONE), urlAccessChecker))) {
            schemaText = reader
                    .lines()
                    .collect(Collectors.joining(System.lineSeparator()));
        } catch (IOException e) {
            throw new RuntimeException("Error reading schema file: " + schemaFilename, e);
        }

        Schema parsedSchema;
        try {
            parsedSchema = SchemaReader.fromString(schemaText);
        } catch (Exception e) {
            throw new RuntimeException("Could not parse schema: " + e);
        }

        long timeoutNanos = timeout == -1 ? Long.MAX_VALUE : TimeUnit.SECONDS.toNanos(timeout);

        try {
            Set<NodeType> nodeTypes = parsedSchema.nodeTypes();
            Set<EdgeType> edgeTypes = parsedSchema.edgeTypes();

            NodeTypeMatchingStrategy nodeTypeStrategy = NodeMatchingStrategyFactory
                    .fromString(strategyName)
                    .getStrategy();
            EdgeTypeMatchingStrategy edgeTypeStrategy = EdgeMatchingStrategyFactory
                    .fromString(strategyName)
                    .getStrategy();
            var preparedNodeTypeStrategy = nodeTypeStrategy.prepareMatcher(nodeTypes);
            var preparedEdgeTypeStrategy = edgeTypeStrategy.prepareMatcher(edgeTypes);

            warmUpMatchers(preparedNodeTypeStrategy, preparedEdgeTypeStrategy);

            long globalStartNanos = System.nanoTime();

            var nodeTimings = tx.getAllNodes().stream()
                    .takeWhile(node -> (System.nanoTime() - globalStartNanos) < timeoutNanos)
                    .filter(node -> ThreadLocalRandom.current().nextDouble() <= p)
                    .map(
                            node -> {
                                var id = node.getElementId();
                                var simpleNode = SimpleNode.of(node);

                                List<NodeType> result = null;
                                long summedTime = 0;

                                for (int i = 0; i < repeatInt; i++) {
                                    long start = System.nanoTime();
                                    result = preparedNodeTypeStrategy.apply(simpleNode).toList();
                                    long end = System.nanoTime();
                                    summedTime += end - start;

                                    // use result so compiler does not delete it to optimize code
                                    blackhole += result.size();
                                }
                                var averageTime = (double) summedTime / repeatInt;

                                return new RawTiming(id, node, false, averageTime,
                                        result.stream().map(nt -> nt.name()).toList());
                            });

            var edgeTimings = tx.getAllRelationships().stream()
                    .takeWhile(node -> (System.nanoTime() - globalStartNanos) < timeoutNanos)
                    .filter(node -> ThreadLocalRandom.current().nextDouble() <= p)
                    .map(
                            edge -> {
                                var id = edge.getElementId();
                                var simpleEdge = SimpleEdge.of(edge);

                                List<EdgeType> result = null;
                                long summedTime = 0;

                                for (int i = 0; i < repeatInt; i++) {
                                    long start = System.nanoTime();
                                    result = preparedEdgeTypeStrategy.apply(simpleEdge).toList();
                                    long end = System.nanoTime();
                                    summedTime += end - start;

                                    // use result so compiler does not delete it to optimize code
                                    blackhole += result.size();
                                }
                                var averageTime = (double) summedTime / repeatInt;

                                return new RawTiming(id, edge, true, averageTime,
                                        result.stream().map(et -> et.name()).toList());
                            });

            return Stream.concat(nodeTimings, edgeTimings);
        } catch (Exception e) {
            throw new RuntimeException("Error while timings validations...");
        }
    }

    // Untimed: matches the first WARMUP_ELEMENTS nodes and edges, results discarded
    private void warmUpMatchers(
            Function<pgschema.validation.schema.Node, Stream<NodeType>> nodeMatcher,
            Function<pgschema.validation.schema.Edge, Stream<EdgeType>> edgeMatcher) {
        try (ResourceIterator<Node> nodes = tx.getAllNodes().iterator()) {
            for (int i = 0; i < WARMUP_ELEMENTS && nodes.hasNext(); i++) {
                blackhole += nodeMatcher.apply(SimpleNode.of(nodes.next())).toList().size();
            }
        }
        try (ResourceIterator<Relationship> edges = tx.getAllRelationships().iterator()) {
            for (int i = 0; i < WARMUP_ELEMENTS && edges.hasNext(); i++) {
                blackhole += edgeMatcher.apply(SimpleEdge.of(edges.next())).toList().size();
            }
        }
    }

    private List<Double> extractSample(DescriptiveStatistics stats, long sampleSize) {
        List<Double> sample = new ArrayList<>();
        double[] allValues = stats.getValues();

        if (allValues == null || allValues.length == 0) {
            return sample;
        }

        for (double val : allValues) {
            sample.add(val);
        }
        int safeSampleSize = (int) Math.min(sampleSize, sample.size());
        Collections.shuffle(sample);
        return sample.subList(0, safeSampleSize);
    }

    @Data
    @AllArgsConstructor
    public static class NodeMatchResult {
        public Node node;
        public List<String> matchedNodeTypes;
    }

    @Data
    @AllArgsConstructor
    public static class EdgeMatchResult {
        public Relationship edge;
        public List<String> matchedEdgeTypes;
    }

    @Data
    @AllArgsConstructor
    public static class NodeOrEdgeMatchResult {
        public Object obj;
        public List<String> matchedTypes;

        public static NodeOrEdgeMatchResult fromNodeMatchResult(NodeMatchResult n) {
            return new NodeOrEdgeMatchResult(n.node, n.matchedNodeTypes);
        }

        public static NodeOrEdgeMatchResult fromEdgeMatchResult(EdgeMatchResult e) {
            return new NodeOrEdgeMatchResult(e.edge, e.matchedEdgeTypes);
        }
    }

    @Data
    @AllArgsConstructor
    public static class TimingResult {
        public String repeat;
        public String strategyName;
        public long numberOfElements;
        public long numberOfCheckedElements;
        public long numberOfTypedResults;
        public long timeGraphElementCount;
        public long timeCallUDP;
        public long timeCountUDPResults;
    }

    public static class ValidationTimingResult {
        public final Map<String, Object> nodes;
        public final Map<String, Object> edges;

        public ValidationTimingResult(Map<String, Object> nodes, Map<String, Object> edges) {
            this.nodes = nodes;
            this.edges = edges;
        }
    }

    @Data
    @AllArgsConstructor
    public static class EntityMetrics {
        public long count;
        public double min;
        public double max;
        public double mean;
        public double median;
        public double stdDev;
        public double q1;
        public double q3;
        public double p99;
        public List<Double> samples;

        public Map<String, Object> toMap() {
            Map<String, Object> map = new HashMap<>();
            map.put("count", this.count);
            map.put("min", this.min);
            map.put("max", this.max);
            map.put("mean", this.mean);
            map.put("median", this.median);
            map.put("stdDev", this.stdDev);
            map.put("q1", this.q1);
            map.put("q3", this.q3);
            map.put("p99", this.p99);
            map.put("samples", this.samples);

            return map;
        }
    }

    @Data
    @AllArgsConstructor
    public static class RawTiming {
        public String objectId;
        public Object object;
        public boolean isEdge;
        public double time;
        public List<String> validationResult;
    }
}
