package pgschema.validation.schema.expression;

import lombok.AllArgsConstructor;
import lombok.Data;
import pgschema.validation.schema.EdgeType;

@Data
@AllArgsConstructor
public class EdgeTypeExpression implements PointerExpression<EdgeType> {
    private EdgeType edgeType;

    @Override
    public EdgeType getPointee() {
        return edgeType;
    }
}
