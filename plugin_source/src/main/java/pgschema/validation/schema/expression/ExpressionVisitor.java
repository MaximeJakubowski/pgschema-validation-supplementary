package pgschema.validation.schema.expression;

public interface ExpressionVisitor<R, T> {
    R visitAndExpression(AndExpression<T> e);

    R visitEmptyExpression(EmptyExpression e);

    R visitXorExpression(XorExpression<T> e);

    R visitLabelExpression(LabelExpression<T> e);

    R visitPointerExpression(PointerExpression<T> e);
}
