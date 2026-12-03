package pgschema.validation.matching.bruteforce.edge;

import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.common.EdgeTypePruner;
import pgschema.validation.matching.bruteforce.BaseTypeFactory;
import pgschema.validation.schema.Edge;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.expression.EdgeTypeExpression;

import java.util.Collection;
import java.util.HashSet;
import java.util.stream.Stream;

public class LazySimpleEdgeTypeMatchingStrategy implements EdgeTypeMatchingStrategy {
    @Override
    public Stream<EdgeType> match(Edge edge, Collection<EdgeType> toMatch) {
        Stream<EdgeType> prunedEdgeTypes_ = new EdgeTypePruner(edge, toMatch)
                .prune();
        var prunedEdgeTypes = prunedEdgeTypes_.toList();

        final var edgeBaseTypeFactory = new BaseTypeFactory(
                new HashSet<>(edge.getLabels()),
                edge.getProperties().keySet());

        final var leftNodeBaseTypeFactory = new BaseTypeFactory(
                new HashSet<>(edge.getLeftNode().getLabels()),
                edge.getLeftNode().getProperties().keySet());

        final var rightNodeBaseTypeFactory = new BaseTypeFactory(
                new HashSet<>(edge.getRightNode().getLabels()),
                edge.getRightNode().getProperties().keySet());

        return prunedEdgeTypes.stream().filter(
                edgeType -> {
                    var visitor = new EdgeTypeBaseTypeVisitor(
                            leftNodeBaseTypeFactory,
                            rightNodeBaseTypeFactory,
                            edgeBaseTypeFactory);
                    var types = visitor.visitPointerExpression(new EdgeTypeExpression(
                            edgeType));
                    // TODO: pretty sure anyMatch might not work (due to sequential or sth...)
                    return types.anyMatch(
                            baseEdgeType -> baseEdgeType.getLeft().containsAllLabelsAndProperties()
                                    && baseEdgeType.getMiddle().containsAllLabelsAndProperties()
                                    && baseEdgeType.getRight().containsAllLabelsAndProperties());
                });
    }
}
