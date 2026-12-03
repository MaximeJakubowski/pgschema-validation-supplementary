package pgschema.validation.schema.expression;

public interface PointerExpression<T> extends Expression<T> {
    T getPointee();

    @Override
    default <R> R visit(ExpressionVisitor<R, T> expressionVisitor) {
        return expressionVisitor.visitPointerExpression(this);
    }
}
