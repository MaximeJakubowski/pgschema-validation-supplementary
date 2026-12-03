package pgschema.validation.matching.automaton.visitors;

import java.util.HashSet;
import java.util.Set;

import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.*;

public class NodeCollectLabelsVisitor implements ExpressionVisitor<Set<String>, NodeType> {
    @Override
    public Set<String> visitAndExpression(AndExpression<NodeType> e) {
        var set1 = e.getExp1().visit(this);
        var set2 = e.getExp2().visit(this);
        set1.addAll(set2);
        return set1;
    }

    @Override
    public Set<String> visitEmptyExpression(EmptyExpression e) {
        return new HashSet<>();
    }

    @Override
    public Set<String> visitXorExpression(XorExpression<NodeType> e) {
        var set1 = e.getExp1().visit(this);
        var set2 = e.getExp2().visit(this);
        set1.addAll(set2);
        return set1;
    }

    @Override
    public Set<String> visitLabelExpression(LabelExpression<NodeType> e) {
        return new HashSet<String>(Set.of(e.getLabel()));
    }

    @Override
    public Set<String> visitPointerExpression(PointerExpression<NodeType> e) {
        var pointee = e.getPointee();
        return pointee.expression().visit(this);
    }
}
