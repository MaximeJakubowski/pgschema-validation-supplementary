package pgschema.validation.matching.bruteforce.node;

import pgschema.validation.matching.bruteforce.BaseType;
import pgschema.validation.matching.bruteforce.BaseTypeFactory;
import pgschema.validation.matching.NodeTypeMatchingStrategy;
import pgschema.validation.matching.common.NodeTypePruner;
import pgschema.validation.schema.Node;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.*;

import java.util.*;
import java.util.stream.Stream;

public class LazySimpleNodeTypeMatchingStrategy implements NodeTypeMatchingStrategy {
    @Override
    public Stream<NodeType> match(Node node, Collection<NodeType> toMatch) {
        Stream<NodeType> prunedNodeTypes_ = new NodeTypePruner(toMatch, node)
                .prune();
        var prunedNodeTypes = prunedNodeTypes_.toList();

        final var factory = new BaseTypeFactory(
                new HashSet<>(node.getLabels()),
                node.getProperties().keySet());

        return prunedNodeTypes.stream().filter(
                nodeType -> {
                    var visitor = new TypeStreamNodeExpressionVisitor(
                            factory);
                    var types = visitor.visitPointerExpression(new NodeTypeExpression(
                            nodeType));
                    // TODO: pretty sure anyMatch might not work (due to sequential or sth...)
                    return types.anyMatch(
                            BaseType::containsAllLabelsAndProperties);
                });
    }
}
