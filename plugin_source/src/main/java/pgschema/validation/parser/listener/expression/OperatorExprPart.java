package pgschema.validation.parser.listener.expression;

import pgschema.validation.schema.GraphObjectType;
import pgschema.validation.schema.expression.AndExpression;
import pgschema.validation.schema.expression.Expression;
import pgschema.validation.schema.expression.XorExpression;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class OperatorExprPart<T extends GraphObjectType> implements ExprPart<T> {
    ExprOperator op;
    ExprPart<T> expr1;
    ExprPart<T> expr2;

    public OperatorExprPart(ExprOperator op, ExprPart<T> expr1, ExprPart<T> expr2) {
        this.op = op;
        this.expr1 = expr1;
        this.expr2 = expr2;
    }

    @Override
    public Expression<T> getExpression(Set<T> types) {
        if (this.op == ExprOperator.AND) {
            return new AndExpression<>(expr1.getExpression(types), expr2.getExpression(types));
        }
        return new XorExpression<>(expr1.getExpression(types), expr2.getExpression(types));
    }

    @Override
    public Set<String> getAllReferences() {
        return Stream.concat(
                expr1.getAllReferences().stream(),
                expr2.getAllReferences().stream()
        ).collect(Collectors.toSet());
    }
}
