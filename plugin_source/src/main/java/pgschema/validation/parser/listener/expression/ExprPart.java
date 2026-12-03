package pgschema.validation.parser.listener.expression;

import pgschema.validation.schema.GraphObjectType;
import pgschema.validation.schema.expression.Expression;

import java.util.Set;

public interface ExprPart<T extends GraphObjectType> {
    // In order to make it a real Expression, we need to use the currently constructed types
    // This is used in the LabelOrRefExprOpen to determine whether it should
    // be converted to a label or a type reference expression.
    // In case it is a reference, it should be in the set (this materialization assumes
    // that the construction is done in the right order based on the dependency graph)
    public Expression<T> getExpression(Set<T> types);

    // Get all values referenced by this expressions (labels or type names)
    public Set<String> getAllReferences();
}
