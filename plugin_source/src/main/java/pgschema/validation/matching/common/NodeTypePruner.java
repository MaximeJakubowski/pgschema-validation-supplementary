package pgschema.validation.matching.common;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import pgschema.validation.schema.Node;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Property;
import pgschema.validation.schema.expression.*;

import java.util.*;
import java.util.stream.Stream;

/**
 * Given a node and node types, prunes node type expression trees that
 * are not covered by the node. Creates new node types with pruned expressions.
 */
@Slf4j
public class NodeTypePruner implements NodeTypeExpressionVisitor<Expression<NodeType>> {
    private final Map<NodeType, NodeType>
            originalNodeTypeToPrunedNodeType = new HashMap<>();
    private final Set<NodeType> visitedNodeTypes = new HashSet<>();

    private final Collection<NodeType> nodeTypesToPrune;

    @Getter
    private final Node node;

    public NodeTypePruner(Collection<NodeType> nodeTypes,
                          Node node) {
        this.node = node;
        nodeTypesToPrune = nodeTypes;
    }


    /**
     * Return new, pruned version of the provided node type. Works recursively.
     * Uses this.originalNodeTypeToPrunedNodeType as cache to not perform computations multiple times
     * for the same node type.
     */
    private NodeType prune(NodeType nodeType) {
        log.debug("Pruning node type %s".formatted(nodeType.name()));

        if (visitedNodeTypes.contains(nodeType)) {
            return originalNodeTypeToPrunedNodeType.get(nodeType);
        }

        visitedNodeTypes.add(nodeType);

        // if we landed here
        // this means, our node type has never been visited
        // and therefore, never has been assigned to the originalNodeTypeToPrunedNodeType mapping
        // so we have to compute it

        var prunedNodeType = pruneNodeTypeFromNodeTypeExpression(nodeType);
        return originalNodeTypeToPrunedNodeType.compute(
                nodeType,
                (ignored1, ignored2) -> prunedNodeType
        );
    }

    private NodeType pruneNodeTypeFromNodeTypeExpression(NodeType nodeType) {
        var labelPropertySpec = nodeType.labelPropertySpec();
        if (!areNodeTypePropertiesCoveredByNode(labelPropertySpec.properties(), this.getNode())) {
            // this node type clearly isn't covered by node
            return null;
        }

        var newRootExpression = nodeType.expression().visit(this);
        if (Objects.isNull(newRootExpression)) {
            return null;
        }
        return new NodeType(nodeType.name(),
                labelPropertySpec.properties(),
                labelPropertySpec.arePropertiesOpen(),
                labelPropertySpec.areLabelsOpen(),
                newRootExpression);
    }

    /**
     * @return new node types being the pruned version of this.nodeTypesToPrune.
     */
    public Stream<NodeType> prune() {
        return nodeTypesToPrune.stream().map(
                this::prune
        ).filter(Objects::nonNull);
    }

    /**
     * Prunes expression.
     * Returns pruned version of expression e.
     * Returns null if expression e can't be covered by nodeType.
     */
    @Override
    public Expression<NodeType> visitAndExpression(AndExpression<NodeType> e) {
        var leftExprPruned = e.getExp1().visit(this);
        if (Objects.isNull(leftExprPruned)) {
            return null;
        }

        var rightExprPruned = e.getExp2().visit(this);
        if (Objects.isNull(rightExprPruned)) {
            return null;
        }

        return new AndExpression<>(leftExprPruned, rightExprPruned);
    }

    @Override
    public Expression<NodeType> visitEmptyExpression(EmptyExpression e) {
        return EmptyExpression.getInstance();
    }

    @Override
    public Expression<NodeType> visitXorExpression(XorExpression<NodeType> e) {
        var leftExprPruned = e.getExp1().visit(this);
        var rightExprPruned = e.getExp2().visit(this);

        if (Objects.isNull(leftExprPruned)) {
            return rightExprPruned;
        }
        if (Objects.isNull(rightExprPruned)) {
            return leftExprPruned;
        }
        return new XorExpression<>(leftExprPruned, rightExprPruned);
    }

    @Override
    public Expression<NodeType> visitLabelExpression(LabelExpression<NodeType> e) {
        if (isLabelCoveredByNode(e.getLabel(), node)) {
            // covered
            return new LabelExpression<>(e.getLabel());
        }
        return null;
    }

    @Override
    public Expression<NodeType> visitPointerExpression(PointerExpression<NodeType> e) {
        var prunedNodeType = this.prune(e.getPointee());
        if (Objects.isNull(prunedNodeType)) {
            return null;
        }
        return new NodeTypeExpression(prunedNodeType);
    }

    public static boolean areNodeTypePropertiesCoveredByNode(Map<String, Property> properties, Node node) {
        for (Property property : properties.values()) {
            if (property.isOptional()) {
                continue;
            }
            if (!node.getProperties().containsKey(property.name())
                    || !node.getProperties().get(property.name())
                    .fitsIn(property.type())) {
                return false;
            }
        }
        return true;
    }

    public static boolean isLabelCoveredByNode(String label, Node node) {
        return node.getLabels().contains(label);
    }
}
