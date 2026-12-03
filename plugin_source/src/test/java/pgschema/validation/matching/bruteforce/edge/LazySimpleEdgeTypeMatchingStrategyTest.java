package pgschema.validation.matching.bruteforce.edge;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.SampleSchemaCreator;
import pgschema.validation.matching.common.EdgeTypeMatchingStrategyTest;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Property;
import pgschema.validation.schema.SimpleEdge;
import pgschema.validation.schema.SimpleNode;
import pgschema.validation.schema.SimplePropertyType;
import pgschema.validation.schema.expression.EdgeTypeExpression;
import pgschema.validation.schema.expression.EmptyExpression;
import pgschema.validation.schema.expression.XorExpression;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class LazySimpleEdgeTypeMatchingStrategyTest extends EdgeTypeMatchingStrategyTest {
    @Override
    protected EdgeTypeMatchingStrategy getEdgeTypeMatchingStrategy() {
        return new LazySimpleEdgeTypeMatchingStrategy();
    }

    @Test
    void testXorEdgeNodes_Positive() {
        var edgeTypes = List.of(
                new EdgeType(
                        "edge type 1",
                        new NodeType(
                                "node type 1", Map.of()),
                        new NodeType("node type 2", Map.of()),
                        new XorExpression<>(
                                new EdgeTypeExpression(
                                        new EdgeType(
                                                "child 1",
                                                new NodeType(
                                                        "node type 3",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.INT, false))),
                                                new NodeType(
                                                        "node type 4",
                                                        Map.of()),
                                                EmptyExpression.getInstance())),
                                new EdgeTypeExpression(
                                        new EdgeType(
                                                "child 2",
                                                new NodeType(
                                                        "node type 5",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.LONG, false))),
                                                new NodeType(
                                                        "node type 6",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.INT, false))),
                                                EmptyExpression.getInstance())))));

        var edge = new SimpleEdge(
                Map.of(),
                List.of(),
                new SimpleNode(
                        Map.of(
                                "property 1", SimplePropertyType.INT),
                        List.of()),
                new SimpleNode(
                        Map.of(
                                "property 1", SimplePropertyType.INT),
                        List.of()));

        var matchedEdgeTypes = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(1, matchedEdgeTypes.size());
        Assertions.assertEquals("edge type 1", matchedEdgeTypes.get(0).name());
    }

    @Test
    void testMmlkgOpenPropertiesAndLabelsEdge() {
        var edgeTypes = SampleSchemaCreator.createMmlkgSchema().edgeTypes();
        var edge = new SimpleEdge(
                Map.of(),
                List.of("HAS"),
                new SimpleNode(
                        Map.of(
                                "value",
                                SimplePropertyType.STRING),
                        List.of("GraphMetaData")),
                new SimpleNode(
                        Map.of(
                                "value",
                                SimplePropertyType.STRING),
                        List.of("creator")));

        var matched = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(2, matched.size());
        Assertions.assertEquals(Set.of("has edge type", "all open edge type"),
                matched.stream().map(EdgeType::name).collect(Collectors.toSet()));
    }
}
