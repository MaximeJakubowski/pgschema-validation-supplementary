package pgschema.validation.schema.expression;

public enum EmptyExpression implements Expression {
    INSTANCE;

    EmptyExpression() {
    }

    @Override
    public boolean isLeafExpression() {
        return true;
    }

    @Override
    public Object visit(ExpressionVisitor expressionVisitor) {
        return expressionVisitor.visitEmptyExpression(this);
    }

    public static EmptyExpression getInstance() {
        return INSTANCE;
    }
}
