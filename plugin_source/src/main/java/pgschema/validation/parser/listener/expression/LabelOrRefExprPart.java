package pgschema.validation.parser.listener.expression;

import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.GraphObjectType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.expression.EdgeTypeExpression;
import pgschema.validation.schema.expression.Expression;
import pgschema.validation.schema.expression.LabelExpression;
import pgschema.validation.schema.expression.NodeTypeExpression;

import java.util.Optional;
import java.util.Set;

public class LabelOrRefExprPart<T extends GraphObjectType> implements ExprPart<GraphObjectType> {
    public String value;
    public boolean isLabel;

//    public LabelOrRefExprPart(String value) {
//        this.value = value;
//    }

    public LabelOrRefExprPart(String value, boolean isLabel) { this.value = value; this.isLabel = isLabel; }

    @Override
    public Expression<GraphObjectType> getExpression(Set<GraphObjectType> types) {
        if (!isLabel) {
            // Try find the element, it should be there if it is a reference (because of our dependency mechanism)
            Optional<GraphObjectType> match = types.stream()
                    .filter(e -> e.name().equals(value))
                    .findAny();

            var result = match.map(foundElement -> { // it is a type reference
                if (foundElement instanceof NodeType n) {
                    return (Expression) new NodeTypeExpression(n);
                }
                return (Expression) new EdgeTypeExpression((EdgeType) foundElement);
            }).orElseThrow(() -> // it is not defined in the given set of objects
                    new RuntimeException("Parsing Error: Invalid typeName Reference \"" + value + "\""));
            return result;
        } else {
            return new LabelExpression<>(value);
        }
    }

    @Override
    public Set<String> getAllReferences() {
        return Set.of(value);
    }
}
