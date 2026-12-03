package pgschema.validation.schema;

import pgschema.validation.schema.expression.Expression;
import pgschema.validation.schema.expression.NodeTypeExpression;

import java.util.Collection;
import java.util.Collections;
import java.util.function.Function;
import java.util.stream.Collectors;

public record EdgeType (String name,
                       LabelPropertySpec labelPropertySpec,
                       Expression<NodeType> endpoint1Expr,
                       Expression<NodeType> endpoint2Expr,
                       Expression<EdgeType> expression) implements GraphObjectType {
    public EdgeType(String name,
                    NodeType endpoint1,
                    NodeType endpoint2,
                    Expression<EdgeType> expression) {
        this(
                name,
                endpoint1,
                endpoint2,
                Collections.emptyList(),
                expression
        );
    }

    public EdgeType(String name,
                    NodeType endpoint1,
                    NodeType endpoint2,
                    Collection<Property> properties,
                    Expression<EdgeType> expression) {
        this(
                name,
                new LabelPropertySpec(
                        properties.stream().collect(Collectors.toMap(
                                        Property::name,
                                        Function.identity(),
                                        (x, y) -> x
                                )
                        )
                ),
                new NodeTypeExpression(endpoint1),
                new NodeTypeExpression(endpoint2),
                expression
        );
    }

    public EdgeType(String name,
                    boolean middleProperties,
                    boolean middleLabels,
                    NodeType endpoint1,
                    NodeType endpoint2,
                    Collection<Property> properties,
                    Expression<EdgeType> expression) {
        this(
                name,
                new LabelPropertySpec(
                        properties.stream().collect(Collectors.toMap(
                                        Property::name,
                                        Function.identity(),
                                        (x, y) -> x
                                )
                        ),
                        middleProperties,
                        middleLabels
                ),
                new NodeTypeExpression(endpoint1),
                new NodeTypeExpression(endpoint2),
                expression
        );
    }
}
