package pgschema.validation.schema.expression;

public interface Expression<T> {
    default boolean isLeafExpression() {
        return false;
    }

    <R> R visit(ExpressionVisitor<R, T> expressionVisitor);
}
