package pgschema.validation.schema.expression;

import lombok.Value;

@Value
public class LabelExpression<T> implements Expression<T> {
    private String label;

    @Override
    public boolean isLeafExpression() {
        return true;
    }

    @Override
    public <R> R visit(ExpressionVisitor<R, T> expressionVisitor) {
        return expressionVisitor.visitLabelExpression(this);
    }
}
