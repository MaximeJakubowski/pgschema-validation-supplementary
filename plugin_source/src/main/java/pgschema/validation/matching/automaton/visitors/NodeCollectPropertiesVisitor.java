package pgschema.validation.matching.automaton.visitors;

import java.util.HashSet;
import java.util.Set;

import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Property;
import pgschema.validation.schema.expression.*;

public class NodeCollectPropertiesVisitor implements ExpressionVisitor<Set<Property>, NodeType> {
    @Override
    public Set<Property> visitAndExpression(AndExpression<NodeType> e) {
        var set1 = e.getExp1().visit(this);
        var set2 = e.getExp2().visit(this);
        set1.addAll(set2);
        return set1;
    }

    @Override
    public Set<Property> visitEmptyExpression(EmptyExpression e) {
        return new HashSet<>();
    }

    @Override
    public Set<Property> visitXorExpression(XorExpression<NodeType> e) {
        var set1 = e.getExp1().visit(this);
        var set2 = e.getExp2().visit(this);
        set1.addAll(set2);
        return set1;
    }

    @Override
    public Set<Property> visitLabelExpression(LabelExpression<NodeType> e) {
        return new HashSet<>();
    }

    @Override
    public Set<Property> visitPointerExpression(PointerExpression<NodeType> e) {
        var pointee = e.getPointee();
        var properties = pointee.labelPropertySpec().properties().values();

        var set1 = new HashSet<>(properties);
        var set2 = pointee.expression().visit(this);
        set1.addAll(set2);

        return set1;
    }
}
