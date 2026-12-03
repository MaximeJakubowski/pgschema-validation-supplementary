package pgschema.validation.schema.expression;

import lombok.AllArgsConstructor;
import lombok.Data;
import pgschema.validation.schema.NodeType;

@Data
@AllArgsConstructor
public class NodeTypeExpression implements PointerExpression<NodeType> {
    private NodeType nodeType;

    @Override
    public NodeType getPointee() {
        return nodeType;
    }
}
