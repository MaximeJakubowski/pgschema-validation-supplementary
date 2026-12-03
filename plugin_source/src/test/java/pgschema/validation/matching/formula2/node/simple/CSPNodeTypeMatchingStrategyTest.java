package pgschema.validation.matching.formula2.node.simple;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import pgschema.validation.matching.SampleSchemaCreator;
import pgschema.validation.matching.formula2.node.CSPNodeTypeMatchingStrategy;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Property;
import pgschema.validation.schema.SimpleNode;
import pgschema.validation.schema.SimplePropertyType;
import pgschema.validation.schema.expression.*;

import java.util.List;
import java.util.Map;

public class CSPNodeTypeMatchingStrategyTest {
    @Test
    void testSimplePersonNodeType() {
        var nodeTypes = SampleSchemaCreator.createTransactionNodeTypes();

        var personNode = new SimpleNode(
                Map.of(
                        "name", SimplePropertyType.STRING),
                List.of("Person"));

        var matchStrategy = new CSPNodeTypeMatchingStrategy();

        var matchingNodeTypes = matchStrategy.match(personNode, nodeTypes).toList();
        Assertions.assertEquals(1, matchingNodeTypes.size());
        Assertions.assertEquals("personType", matchingNodeTypes.get(0).name());
    }

    @Test
    void testCustomerType() {
        var nodeTypes = SampleSchemaCreator.createTransactionNodeTypes();

        var customerNode = new SimpleNode(
                Map.of(
                        "name", SimplePropertyType.STRING,
                        "id", SimplePropertyType.INT),
                List.of("Person", "Customer"));

        var matchedNodeTypes = new CSPNodeTypeMatchingStrategy().match(customerNode,
                nodeTypes).toList();
        Assertions.assertEquals(1, matchedNodeTypes.size());
        Assertions.assertEquals("customerType", matchedNodeTypes.get(0).name());
    }

    @Test
    void testMultiLevelManyNodeTypes() {
        var node = new SimpleNode(
                Map.of(
                        "float property", SimplePropertyType.FLOAT,
                        "int property", SimplePropertyType.INT,
                        "date property", SimplePropertyType.DATE),
                List.of(
                        "label1",
                        "label2",
                        "label3"));

        var nodeTypeIntProperty = new NodeType(
                "prop int",
                Map.of(
                        "int property", new Property("int property", SimplePropertyType.INT, false)));

        var nodeTypeLongProperty = new NodeType(
                "prop long",
                Map.of("float property", new Property("float property", SimplePropertyType.FLOAT, false)));

        var nodeTypeDateProperty = new NodeType(
                "prop date",
                Map.of("date property", new Property("date property", SimplePropertyType.DATE, false)));

        var toPruneLeafNodeType = new NodeType(
                "leaf1",
                Map.of("float property", new Property("date property", SimplePropertyType.INT, false)),
                true,
                true,
                EmptyExpression.getInstance());

        var nodeTypeLabel3 = new NodeType(
                "blah",
                Map.of(),
                false,
                false,
                new XorExpression<>(
                        new LabelExpression<>("label3"),
                        new AndExpression<>(
                                new NodeTypeExpression(toPruneLeafNodeType),
                                new NodeTypeExpression(toPruneLeafNodeType))));

        var nodeTypeLabel2 = new NodeType(
                "blah2",
                Map.of(),
                false,
                false,
                new XorExpression<>(
                        new LabelExpression<>("label2"),
                        new XorExpression<>(
                                new NodeTypeExpression(toPruneLeafNodeType),
                                new NodeTypeExpression(toPruneLeafNodeType))));

        var nodeType1 = new NodeType(
                "root",
                Map.of(),
                false,
                false,
                new AndExpression<>(
                        new LabelExpression<>(
                                "label1"),
                        new AndExpression<>(
                                new AndExpression<>(
                                        new NodeTypeExpression(nodeTypeIntProperty),
                                        new NodeTypeExpression(nodeTypeDateProperty)),
                                new XorExpression<>(
                                        new NodeTypeExpression(toPruneLeafNodeType),
                                        new XorExpression<>(
                                                new AndExpression<>(
                                                        new AndExpression<>(
                                                                new NodeTypeExpression(nodeTypeLongProperty),
                                                                new NodeTypeExpression(nodeTypeLabel2)),
                                                        new XorExpression<>(
                                                                new AndExpression<>(
                                                                        new NodeTypeExpression(nodeTypeLongProperty),
                                                                        new NodeTypeExpression(toPruneLeafNodeType)),
                                                                new NodeTypeExpression(nodeTypeLabel3))),
                                                new NodeTypeExpression(toPruneLeafNodeType))))));

        var matchedNodeTypes = new CSPNodeTypeMatchingStrategy().match(
                node,
                List.of(toPruneLeafNodeType, toPruneLeafNodeType, nodeTypeLabel3, nodeTypeLabel2, nodeTypeDateProperty,
                        nodeTypeLongProperty, nodeTypeIntProperty, nodeType1))
                .toList();
        Assertions.assertEquals(1, matchedNodeTypes.size());
        Assertions.assertEquals("root", matchedNodeTypes.get(0).name());

        var matchedNodeTypes2 = new CSPNodeTypeMatchingStrategy().match(
                node,
                List.of(toPruneLeafNodeType, toPruneLeafNodeType, nodeTypeLabel3, nodeTypeLabel2, nodeTypeDateProperty,
                        nodeTypeLongProperty, nodeTypeIntProperty))
                .toList();
        Assertions.assertEquals(0, matchedNodeTypes2.size());
    }

    @Test
    void testXor() {
        var nodeType = new NodeType(
                "xor",
                Map.of(),
                false,
                false,
                new XorExpression<>(
                        new LabelExpression<>("x"),
                        new LabelExpression<>("y")));
        var nodeTypes = List.of(nodeType);

        var node = new SimpleNode(
                Map.of(),
                List.of("x", "y"));

        var matchingNodeTypes = new CSPNodeTypeMatchingStrategy().match(node, nodeTypes).toList();
        Assertions.assertTrue(matchingNodeTypes.isEmpty());
    }

    @Test
    void testXorOk() {
        var nodeType = new NodeType(
                "xor",
                Map.of(),
                false,
                false,
                new XorExpression<>(
                        new LabelExpression<>("x"),
                        new LabelExpression<>("y")));
        var nodeTypes = List.of(nodeType);

        var node = new SimpleNode(
                Map.of(),
                List.of("y"));

        var matchingNodeTypes = new CSPNodeTypeMatchingStrategy().match(node, nodeTypes).toList();
        Assertions.assertEquals(1, matchingNodeTypes.size());
        Assertions.assertEquals("xor", matchingNodeTypes.get(0).name());
    }

    @Test
    void testAnd() {
        var nodeType = new NodeType(
                "and",
                Map.of(),
                false,
                false,
                new AndExpression<>(
                        new LabelExpression<>("x"),
                        new LabelExpression<>("y")));
        var nodeTypes = List.of(nodeType);

        var node = new SimpleNode(
                Map.of(),
                List.of("x", "y"));

        var matchingNodeTypes = new CSPNodeTypeMatchingStrategy().match(node, nodeTypes).toList();
        Assertions.assertEquals(1, matchingNodeTypes.size());
    }
}
