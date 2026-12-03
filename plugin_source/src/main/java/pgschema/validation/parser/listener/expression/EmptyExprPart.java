package pgschema.validation.parser.listener.expression;

import pgschema.validation.schema.GraphObjectType;
import pgschema.validation.schema.expression.EmptyExpression;
import pgschema.validation.schema.expression.Expression;

import java.util.HashSet;
import java.util.Set;

public class EmptyExprPart<T extends GraphObjectType> implements ExprPart<T> {
    @Override
    public Expression<T> getExpression(Set<T> types) {
        return EmptyExpression.getInstance();
    }

    @Override
    public Set<String> getAllReferences() {
        return new HashSet<>();
    }
}
