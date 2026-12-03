package pgschema.validation.matching.automaton.visitors;

import java.util.HashSet;
import java.util.Set;

import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.expression.*;

public class EdgeCollectNodesLabelsVisitor implements ExpressionVisitor<Set<String>, EdgeType> {
    @Override
    public Set<String> visitAndExpression(AndExpression<EdgeType> e) {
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
    public Set<String> visitXorExpression(XorExpression<EdgeType> e) {
        var set1 = e.getExp1().visit(this);
        var set2 = e.getExp2().visit(this);
        set1.addAll(set2);
        return set1;
    }

    @Override
    public Set<String> visitLabelExpression(LabelExpression<EdgeType> e) {
        return new HashSet<>();
    }

    @Override
    public Set<String> visitPointerExpression(PointerExpression<EdgeType> e) {
        var set1 = e.getPointee().endpoint1Expr().visit(new NodeCollectLabelsVisitor());
        var set2 = e.getPointee().endpoint2Expr().visit(new NodeCollectLabelsVisitor());
        var set3 = e.getPointee().expression().visit(this);
        set1.addAll(set2);
        set1.addAll(set3);
        return set1;
    }
}
