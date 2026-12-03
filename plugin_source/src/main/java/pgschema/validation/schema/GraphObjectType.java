package pgschema.validation.schema;

import pgschema.validation.schema.expression.Expression;

public interface GraphObjectType {
    String name();

    LabelPropertySpec labelPropertySpec();
    Expression<? extends GraphObjectType> expression();
}
