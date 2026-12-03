package pgschema.validation.matching.formula.hierarchy.edge;

import lombok.Getter;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.*;

import java.util.*;

public class EdgeTypeHierarchyCreatorVisitor implements EdgeTypeExpressionVisitor<Void> {
    NodeTypeAccumulatorVisitor leftEndpointVisitor = new NodeTypeAccumulatorVisitor();
    NodeTypeAccumulatorVisitor rightEndpointVisitor = new NodeTypeAccumulatorVisitor();

    public Set<NodeType> getLeftEndpointNodeTypes() {
        return leftEndpointVisitor.getEncounteredNodeTypes();
    }

    public Set<NodeType> getRightEndpointNodeTypes() {
        return rightEndpointVisitor.getEncounteredNodeTypes();
    }

    @Getter
    private final Map<EdgeType, Collection<EdgeType>> edgeType2Successors = new HashMap<>();
    private EdgeType currentParent;
    private final Set<EdgeType> visited = new HashSet<>();

    public EdgeTypeHierarchyCreatorVisitor() {
    }

    public void visitEdgeType(EdgeType edgeType) {
        currentParent = edgeType;

        edgeType2Successors.putIfAbsent(
                edgeType,
                new HashSet<>()
        );

        edgeType.endpoint1Expr().visit(this.leftEndpointVisitor);
        edgeType.endpoint2Expr().visit(this.rightEndpointVisitor);
        edgeType.expression().visit(this);
    }

    @Override
    public Void visitAndExpression(AndExpression<EdgeType> e) {
        e.getExp1().visit(this);
        e.getExp2().visit(this);
        return null;
    }

    @Override
    public Void visitEmptyExpression(EmptyExpression e) {
        return null;
    }

    @Override
    public Void visitXorExpression(XorExpression<EdgeType> e) {
        e.getExp1().visit(this);
        e.getExp2().visit(this);
        return null;
    }

    @Override
    public Void visitLabelExpression(LabelExpression<EdgeType> e) {
        return null;
    }

    @Override
    public Void visitPointerExpression(PointerExpression<EdgeType> e) {
        var edgeType = e.getPointee();

        edgeType2Successors.putIfAbsent(
                edgeType,
                new HashSet<>()
        );

        edgeType2Successors.get(currentParent).add(edgeType);

        if (visited.contains(edgeType)) {
            return null;
        }

        visited.add(edgeType);
        var currentParentCopy = currentParent;
        this.visitEdgeType(edgeType);
        currentParent = currentParentCopy;

        return null;
    }
}

@Getter
class NodeTypeAccumulatorVisitor implements NodeTypeExpressionVisitor<Void> {
    private final Set<NodeType> encounteredNodeTypes = new HashSet<>();

    @Override
    public Void visitAndExpression(AndExpression<NodeType> e) {
        e.getExp1().visit(this);
        e.getExp2().visit(this);
        return null;
    }

    @Override
    public Void visitEmptyExpression(EmptyExpression e) {
        return null;
    }

    @Override
    public Void visitXorExpression(XorExpression<NodeType> e) {
        e.getExp1().visit(this);
        e.getExp2().visit(this);
        return null;
    }

    @Override
    public Void visitLabelExpression(LabelExpression<NodeType> e) {
        return null;
    }

    @Override
    public Void visitPointerExpression(PointerExpression<NodeType> e) {
        encounteredNodeTypes.add(e.getPointee());
        return null;
    }
}
