package pgschema.validation.matching.common;

import pgschema.validation.schema.*;
import pgschema.validation.schema.expression.*;

import java.util.*;
import java.util.stream.Stream;

public class EdgeTypePruner implements ExpressionVisitor<Expression<EdgeType>, EdgeType> {
    private NodeTypePruner leftNodeTypePruner;
    private NodeTypePruner rightNodeTypePruner;
    private final Set<EdgeType> visitedEdgeTypes = new HashSet<>();
    private final Map<EdgeType, EdgeType> originalEdgeTypeToPrunedEdgeType = new HashMap<>();

    private final Edge edge;
    private final Collection<EdgeType> edgeTypesToPrune;

    public EdgeTypePruner(Edge edge,
                          Collection<EdgeType> edgeTypesToPrune) {
        this.edge = edge;
        this.edgeTypesToPrune = edgeTypesToPrune;
        // we actually need to pruners - one for each node that the edge connects
        // each of them will prune differently
        // fortunately, node types are immutable (so node type pruners can't modify them, therefore
        // they can work on the same type hierarchy given different nodes simultaneously)
        this.leftNodeTypePruner = new NodeTypePruner(Collections.emptyList(),
                edge.getLeftNode());
        this.rightNodeTypePruner = new NodeTypePruner(Collections.emptyList(),
                edge.getRightNode());
    }

    public Stream<EdgeType> prune() {
        return edgeTypesToPrune.stream().map(
                this::prune
        ).filter(Objects::nonNull);
    }


    // TODO: copy pasting, duplicated code, logic is almost the same for node type pruner...
    @Override
    public Expression<EdgeType> visitAndExpression(AndExpression<EdgeType> e) {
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
    public Expression<EdgeType> visitEmptyExpression(EmptyExpression e) {
        return EmptyExpression.getInstance();
    }

    @Override
    public Expression<EdgeType> visitXorExpression(XorExpression<EdgeType> e) {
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
    public Expression<EdgeType> visitLabelExpression(LabelExpression<EdgeType> e) {
        if (isLabelCoveredByEdge(e.getLabel(), edge)) {
            // covered
            return new LabelExpression<>(e.getLabel());
        }
        return null;
    }

    @Override
    public Expression<EdgeType> visitPointerExpression(PointerExpression<EdgeType> e) {
        var prunedEdgeType = this.prune(e.getPointee());
        if (Objects.isNull(prunedEdgeType)) {
            return null;
        }
        return new EdgeTypeExpression(prunedEdgeType);
    }

    /**
     * Return new, pruned version of the provided node type. Works recursively.
     * Uses this.originalNodeTypeToPrunedNodeType as cache to not perform computations multiple times
     * for the same node type.
     */
    private EdgeType prune(EdgeType edgeType) {
        if (visitedEdgeTypes.contains(edgeType)) {
            return originalEdgeTypeToPrunedEdgeType.get(edgeType);
        }

        visitedEdgeTypes.add(edgeType);

        var prunedEdgeType = pruneEdgeType(edgeType);

        return originalEdgeTypeToPrunedEdgeType.compute(
                edgeType,
                (ignored1, ignored2) -> prunedEdgeType
        );
    }

    private EdgeType pruneEdgeType(EdgeType edgeType) {
        var labelPropertySpec = edgeType.labelPropertySpec();
        if (!areEdgeTypePropertiesCoveredByEdge(labelPropertySpec.properties(), this.edge)) {
            // this edge type clearly isn't covered by edge
            return null;
        }

        var prunedNode1Expression = edgeType.endpoint1Expr().visit(leftNodeTypePruner);
        if (Objects.isNull(prunedNode1Expression)) {
            return null;
        }

        var prunedNode2Expression = edgeType.endpoint2Expr().visit(rightNodeTypePruner);
        if (Objects.isNull(prunedNode2Expression)) {
            return null;
        }

        var newRootExpression = edgeType.expression().visit(this);
        if (Objects.isNull(newRootExpression)) {
            return null;
        }

        return new EdgeType(
                edgeType.name(),
                labelPropertySpec,
                prunedNode1Expression,
                prunedNode2Expression,
                newRootExpression
        );
    }


    // TODO: bolierplate code taken from NodeTypePruner
    public static boolean areEdgeTypePropertiesCoveredByEdge(Map<String, Property> properties, Edge edge) {
        for (Property property : properties.values()) {
            if (property.isOptional()) {
                continue;
            }
            if (!edge.getProperties().containsKey(property.name())
                    || !edge.getProperties().get(property.name())
                    .fitsIn(property.type())) {
                return false;
            }
        }
        return true;
    }

    public static boolean isLabelCoveredByEdge(String label, Edge edge) {
        return edge.getLabels().contains(label);
    }
}
