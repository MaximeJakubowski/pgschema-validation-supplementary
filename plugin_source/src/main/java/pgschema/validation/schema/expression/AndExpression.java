package pgschema.validation.schema.expression;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AndExpression<T> implements Expression<T> {
    private Expression<T> exp1;
    private Expression<T> exp2;


    @Override
    public <R> R visit(ExpressionVisitor<R, T> expressionVisitor) {
        return expressionVisitor.visitAndExpression(this);
    }
}
