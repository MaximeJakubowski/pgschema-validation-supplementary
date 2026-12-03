package pgschema.validation.schema;

import pgschema.validation.schema.expression.AndExpression;
import pgschema.validation.schema.expression.EmptyExpression;
import pgschema.validation.schema.expression.Expression;
import pgschema.validation.schema.expression.LabelExpression;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public record NodeType(String name,
                       LabelPropertySpec labelPropertySpec,
                       Expression<NodeType> expression) implements GraphObjectType {
    public NodeType(String name) {
        this(name, Map.of());
    }

    public NodeType(String name,
                    Map<String, Property> properties) {
        this(name,
                new LabelPropertySpec(properties),
                EmptyExpression.getInstance());
    }

    public NodeType(String name,
                    Map<String, Property> properties,
                    boolean arePropertiesOpen,
                    boolean areLabelsOpen,
                    Expression<NodeType> expression) {
        this(name,
                new LabelPropertySpec(
                        properties,
                        arePropertiesOpen,
                        areLabelsOpen
                ),
                expression);
    }

    public NodeType(String name,
                    Collection<Property> properties,
                    Collection<String> labels) {
        this(name, properties, labels, false, false);
    }

    public NodeType(String name,
                    Collection<Property> properties,
                    Collection<String> labels,
                    boolean arePropertiesOpen,
                    boolean areLabelsOpen) {
        this(
                name,
                properties.stream().collect(Collectors.toMap(
                                Property::name,
                                Function.identity(),
                                (x, y) -> x
                        )
                ),
                arePropertiesOpen,
                areLabelsOpen,
                labels.stream().reduce(
                        (Expression<NodeType>) EmptyExpression.getInstance(), // TODO: wonder if that cast will work
                        (exp, label) -> new AndExpression<>(
                                exp,
                                new LabelExpression<>(label)
                        ),
                        (x, y) -> x
                )
        );
    }

    public NodeType(String name,
                    Collection<Property> properties,
                    Expression<NodeType> labelExpression) {
        this(
                name,
                properties,
                labelExpression,
                false,
                false
        );
    }

    public NodeType(String name,
                    Collection<Property> properties,
                    Expression<NodeType> expression,
                    boolean arePropertiesOpen,
                    boolean areLabelsOpen) {
        this(
                name,
                properties.stream().collect(Collectors.toMap(
                                Property::name,
                                Function.identity(),
                                (x, y) -> x
                        )
                ),
                arePropertiesOpen,
                areLabelsOpen,
                expression
        );
    }
}
