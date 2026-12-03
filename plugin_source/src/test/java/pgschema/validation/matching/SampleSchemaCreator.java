package pgschema.validation.matching;

import pgschema.validation.schema.*;
import pgschema.validation.schema.expression.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class SampleSchemaCreator {
    public static Schema createTransactionSchema() {
        var personType = new NodeType("personType",
                List.of(new Property("name", SimplePropertyType.STRING, false)),
                new LabelExpression<>("Person"));

        var customerType = new NodeType("customerType",
                List.of(new Property("id", SimplePropertyType.INT, false)),
                new AndExpression<>(new NodeTypeExpression(personType),
                        new LabelExpression<>("Customer")));

        var creditCardType = new NodeType("creditCardType",
                List.of(new Property("num", SimplePropertyType.STRING)),
                new LabelExpression<>("CreditCard"));

        var transactionType = new NodeType("transactionType",
                List.of(new Property("num",
                        SimplePropertyType.STRING)),
                new LabelExpression<>("Transaction"));

        var accountType = new NodeType(
                "accountType",
                List.of(new Property(
                        "id",
                        SimplePropertyType.INT)),
                new LabelExpression<>("Account"));

        var ownsType = new EdgeType(
                "ownsType",
                customerType,
                accountType,
                new LabelExpression<>("owns"));

        var usesType = new EdgeType(
                "usesType",
                customerType,
                creditCardType,
                new LabelExpression<>("uses"));

        var chargesType = new EdgeType(
                "chargesType",
                transactionType,
                creditCardType,
                List.of(
                        new Property("amount", SimplePropertyType.FLOAT)),
                new LabelExpression<>("charges"));

        var activityType = new EdgeType(
                "activityType",
                transactionType,
                accountType,
                new XorExpression<>(new LabelExpression<>("deposits"), new LabelExpression<>("withdraws")));

        return new Schema(
                Set.of(
                        personType,
                        customerType,
                        creditCardType,
                        transactionType,
                        accountType),
                Set.of(
                        ownsType,
                        usesType,
                        chargesType,
                        activityType));
    }

    public static Schema createExamplePersonSchema() {
        var personType = new NodeType("personType",
                List.of(new Property(
                        "name",
                        SimplePropertyType.STRING,
                        false)),
                new LabelExpression<>("Person"));

        return new Schema(
                Set.of(
                        personType),
                Set.of());
    }

    public static List<NodeType> createTransactionNodeTypes() {
        return createTransactionSchema().nodeTypes().stream().toList();
    }

    public static Schema createMmlkgSchema() {
        var optionalValueOpenOpen = new NodeType("OPT Value Property, Open Labels, Open Properties",
                Map.of(
                        "value", new Property(
                                "value",
                                SimplePropertyType.STRING,
                                true)),
                true,
                true,
                EmptyExpression.getInstance());

        var valueOpenOpen = new NodeType("Value Property, Open Labels, Open Properties",
                Map.of(
                        "value", new Property(
                                "value",
                                SimplePropertyType.STRING,
                                false)),
                true,
                true,
                EmptyExpression.getInstance());

        var valueOpenClosed = new NodeType("Value Property, Open Labels, Closed Properties",
                Map.of(
                        "value", new Property(
                                "value",
                                SimplePropertyType.STRING,
                                false)),
                true,
                false,
                EmptyExpression.getInstance());

        var valueClosedOpen = new NodeType("Value Property, Closed Labels, Open Properties",
                Map.of(
                        "value", new Property(
                                "value",
                                SimplePropertyType.STRING,
                                false)),
                false,
                true,
                EmptyExpression.getInstance());

        var valueClosedClosed = new NodeType("Value Property, Closed Labels, Closed Properties",
                Map.of(
                        "value", new Property(
                                "value",
                                SimplePropertyType.STRING,
                                false)),
                false,
                false,
                EmptyExpression.getInstance());

        var variables = new NodeType("Inheritance from Open Open Value Property, other properties",
                Map.of(
                        "notation", new Property(
                                "notation",
                                SimplePropertyType.STRING,
                                false),
                        "xmlid", new Property(
                                "xmlid",
                                SimplePropertyType.STRING,
                                false),
                        "uuid", new Property(
                                "uuid",
                                SimplePropertyType.STRING,
                                false)),
                false,
                false,
                new NodeTypeExpression(
                        valueOpenOpen));

        var variablesOptionalValue = new NodeType("Inheritance from Open Open OPT Value Property, other properties",
                Map.of(
                        "notation", new Property(
                                "notation",
                                SimplePropertyType.STRING,
                                false),
                        "xmlid", new Property(
                                "xmlid",
                                SimplePropertyType.STRING,
                                false),
                        "uuid", new Property(
                                "uuid",
                                SimplePropertyType.STRING,
                                false)),
                false,
                false,
                new NodeTypeExpression(
                        optionalValueOpenOpen));

        var nodeTypes = Set.of(valueOpenOpen, valueOpenClosed, valueClosedOpen, valueClosedClosed, variables,
                optionalValueOpenOpen,
                variablesOptionalValue);

        var hasEdge = new EdgeType(
                "has edge type",
                optionalValueOpenOpen,
                valueOpenOpen,
                new LabelExpression<>("HAS"));

        var allOpenEdge = new EdgeType(
                "all open edge type",
                new LabelPropertySpec(
                        Map.of(),
                        true,
                        true),
                new NodeTypeExpression(optionalValueOpenOpen),
                new NodeTypeExpression(optionalValueOpenOpen),
                EmptyExpression.getInstance());

        var xmlidMemberEdgeType = new EdgeType(
                "xmlid member xmlid edge type",
                new NodeType("xmlid left",
                        Map.of(
                                "xmlid", new Property(
                                        "xmlid",
                                        SimplePropertyType.STRING)),
                        true,
                        true,
                        EmptyExpression.getInstance()),
                new NodeType("xmlid right",
                        Map.of(
                                "xmlid", new Property(
                                        "xmlid",
                                        SimplePropertyType.STRING)),
                        true,
                        true,
                        EmptyExpression.getInstance()),
                List.of(),
                new LabelExpression<>("MEMBER"));

        var edgeTypes = Set.of(hasEdge, allOpenEdge, xmlidMemberEdgeType);

        return new Schema(
                nodeTypes,
                edgeTypes);
    }
}
