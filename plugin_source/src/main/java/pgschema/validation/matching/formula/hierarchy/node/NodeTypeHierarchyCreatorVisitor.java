package pgschema.validation.matching.formula.hierarchy.node;

import lombok.Getter;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.*;

import java.util.*;

class NodeTypeHierarchyCreatorVisitor implements NodeTypeExpressionVisitor<Void> {
    @Getter
    private final Map<NodeType, Collection<NodeType>> nodeType2Successors = new HashMap<>();
    private NodeType currentParent;
    private final Set<NodeType> visited = new HashSet<>();

    public NodeTypeHierarchyCreatorVisitor() {
    }

    public void visitNodeType(NodeType nodeType) {
        currentParent = nodeType;

        nodeType2Successors.putIfAbsent(
                nodeType,
                new HashSet<>()
        );

        nodeType.expression().visit(this);
    }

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
        var nodeType = e.getPointee();

        nodeType2Successors.putIfAbsent(
                nodeType,
                new HashSet<>()
        );

        nodeType2Successors.get(
                currentParent
        ).add(nodeType);

        if (visited.contains(nodeType)) {
            return null;
        }

        visited.add(nodeType);
        var currentParentCopy = currentParent;
        this.visitNodeType(nodeType);
        currentParent = currentParentCopy;
        return null;
    }
}
