package pgschema.validation.matching.automaton.node;

import org.jgrapht.alg.util.Pair;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import pgschema.validation.matching.SampleSchemaCreator;
import pgschema.validation.schema.ListPropertyType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Property;
import pgschema.validation.schema.SimpleNode;
import pgschema.validation.schema.SimplePropertyType;
import pgschema.validation.schema.expression.*;

import java.util.List;
import java.util.Map;

public class AutomatonNodeTypeMatchingStrategyTest {
    @Test
    void testSimplePersonNodeType() {
        var nodeTypes = SampleSchemaCreator.createTransactionNodeTypes();

        var personNode = new SimpleNode(
                Map.of("name", SimplePropertyType.STRING), List.of("Person"));

        var nodeTypeChecker = new AutomatonNodeTypeMatchingStrategy();
        var matchingNodeTypes = nodeTypeChecker.match(personNode, nodeTypes).toList();

        Assertions.assertEquals(1, matchingNodeTypes.size());
        Assertions.assertEquals("personType", matchingNodeTypes.get(0).name());
    }

    @Test
    void testCustomerType() {
        var nodeTypes = SampleSchemaCreator.createTransactionNodeTypes();

        var customerNode = new SimpleNode(
                Map.of("name", SimplePropertyType.STRING, "id", SimplePropertyType.INT),
                List.of("Person", "Customer"));

        var nodeTypeChecker = new AutomatonNodeTypeMatchingStrategy();

        var matchedNodeTypes = nodeTypeChecker.match(customerNode, nodeTypes).toList();
        Assertions.assertEquals(1, matchedNodeTypes.size());
        Assertions.assertEquals("customerType", matchedNodeTypes.get(0).name());
    }

    @Test
    void testMultiLevelManyNodeTypes() {
        var node = new SimpleNode(
                Map.of("float property", SimplePropertyType.FLOAT, "int property",
                        SimplePropertyType.INT, "date property", SimplePropertyType.DATE),
                List.of("label1", "label2", "label3"));

        var nodeTypeIntProperty = new NodeType("prop int", Map.of("int property",
                new Property("int property", SimplePropertyType.INT, false)));

        var nodeTypeLongProperty = new NodeType("prop long", Map.of("float property",
                new Property("float property", SimplePropertyType.FLOAT, false)));

        var nodeTypeDateProperty = new NodeType("prop date", Map.of("date property",
                new Property("date property", SimplePropertyType.DATE, false)));

        var toPruneLeafNodeType = new NodeType("leaf1",
                Map.of("float property",
                        new Property("date property", SimplePropertyType.INT, false)),
                true, true, EmptyExpression.getInstance());

        var nodeTypeLabel3 = new NodeType("blah", Map.of(), false, false,
                new XorExpression<>(new LabelExpression<>("label3"),
                        new AndExpression<>(new NodeTypeExpression(toPruneLeafNodeType),
                                new NodeTypeExpression(toPruneLeafNodeType))));

        var nodeTypeLabel2 = new NodeType("blah2", Map.of(), false, false,
                new XorExpression<>(new LabelExpression<>("label2"),
                        new XorExpression<>(new NodeTypeExpression(toPruneLeafNodeType),
                                new NodeTypeExpression(toPruneLeafNodeType))));

        var nodeType1 = new NodeType("root", Map.of(), false, false,
                new AndExpression<>(new LabelExpression<>("label1"), new AndExpression<>(
                        new AndExpression<>(new NodeTypeExpression(nodeTypeIntProperty),
                                new NodeTypeExpression(nodeTypeDateProperty)),
                        new XorExpression<>(new NodeTypeExpression(toPruneLeafNodeType),
                                new XorExpression<>(new AndExpression<>(
                                        new AndExpression<>(new NodeTypeExpression(
                                                nodeTypeLongProperty),
                                                new NodeTypeExpression(nodeTypeLabel2)),
                                        new XorExpression<>(new AndExpression<>(
                                                new NodeTypeExpression(nodeTypeLongProperty),
                                                new NodeTypeExpression(toPruneLeafNodeType)),
                                                new NodeTypeExpression(nodeTypeLabel3))),
                                        new NodeTypeExpression(toPruneLeafNodeType))))));

        var matchedNodeTypes = new AutomatonNodeTypeMatchingStrategy().match(node,
                List.of(toPruneLeafNodeType, toPruneLeafNodeType, nodeTypeLabel3, nodeTypeLabel2,
                        nodeTypeDateProperty, nodeTypeLongProperty, nodeTypeIntProperty, nodeType1))
                .toList();
        Assertions.assertEquals(1, matchedNodeTypes.size());
        Assertions.assertEquals("root", matchedNodeTypes.get(0).name());

        var matchedNodeTypes2 = new AutomatonNodeTypeMatchingStrategy().match(node,
                List.of(toPruneLeafNodeType, toPruneLeafNodeType, nodeTypeLabel3, nodeTypeLabel2,
                        nodeTypeDateProperty, nodeTypeLongProperty, nodeTypeIntProperty))
                .toList();
        Assertions.assertEquals(0, matchedNodeTypes2.size());
    }

    @Test
    void testXor() {
        var nodeType = new NodeType("xor", Map.of(), false, false,
                new XorExpression<>(new LabelExpression<>("x"), new LabelExpression<>("y")));
        var nodeTypes = List.of(nodeType);

        var node = new SimpleNode(Map.of(), List.of("x", "y"));

        var nodeTypeChecker = new AutomatonNodeTypeMatchingStrategy();
        var matchingNodeTypes = nodeTypeChecker.match(node, nodeTypes).toList();

        Assertions.assertTrue(matchingNodeTypes.isEmpty());
    }

    @Test
    void testAnd() {
        var nodeType = new NodeType("and", Map.of(), false, false,
                new AndExpression<>(new LabelExpression<>("x"), new LabelExpression<>("y")));
        var nodeTypes = List.of(nodeType);

        var node = new SimpleNode(Map.of(), List.of("x", "y"));

        var nodeTypeChecker = new AutomatonNodeTypeMatchingStrategy();
        var matchingNodeTypes = nodeTypeChecker.match(node, nodeTypes).toList();

        Assertions.assertEquals(1, matchingNodeTypes.size());
    }

    @Test
    void testXor2() {
        var ndoeType = new NodeType("cos", Map.of(), false, false,
                new XorExpression<>(
                        new NodeTypeExpression(new NodeType("cos1",
                                Map.of("float property",
                                        new Property("x", SimplePropertyType.INT,
                                                false)),
                                false, false, new LabelExpression<>("x"))),
                        new NodeTypeExpression(new NodeType("cos2",
                                Map.of("float property",
                                        new Property("y", SimplePropertyType.INT,
                                                false)),
                                false, false, new LabelExpression<>("y")))));

        var nodeTypes = List.of(ndoeType);

        var node = new SimpleNode(Map.of("y", SimplePropertyType.INT), List.of("x"));

        var matchingNodeTypes = new AutomatonNodeTypeMatchingStrategy().match(node, nodeTypes).toList();

        Assertions.assertEquals(0, matchingNodeTypes.size());
    }

    @Test
    void testOpenCombinations() {
        var leftNodeType = new NodeType("openType", Map.of(), true, true, new LabelExpression<>("x"));
        var rightNodeType = new NodeType("closedType", Map.of(), false, false, new LabelExpression<>("y"));
        var nodeType = new NodeType("type", Map.of(), false, false, new XorExpression<>(
                new NodeTypeExpression(leftNodeType), new NodeTypeExpression(rightNodeType)));

        var nodeTypes = List.of(nodeType);

        var node1 = new SimpleNode(Map.of(), List.of("x"));
        var node2 = new SimpleNode(Map.of(), List.of("y"));
        var node3 = new SimpleNode(Map.of(), List.of("x", "z"));
        var node4 = new SimpleNode(Map.of(), List.of("y", "z"));

        var nodes_and_results = List.of(Pair.of(node1, 1), Pair.of(node2, 1), Pair.of(node3, 1), Pair.of(node4, 0));

        var macher = new AutomatonNodeTypeMatchingStrategy().prepareMatcher(nodeTypes);

        for (var node_res : nodes_and_results) {
            var res = macher.apply(node_res.getFirst()).toList();
            Assertions.assertEquals(node_res.getSecond(), res.size());
        }

    }

    @Test
    void testOpenCombinations2() {
        var leftNodeType = new NodeType("openType", Map.of(), true, true, new LabelExpression<>("x"));
        var rightNodeType = new NodeType("closedType", Map.of(), false, false, new LabelExpression<>("y"));
        var nodeType = new NodeType("type", Map.of(), false, false, new AndExpression<>(
                new NodeTypeExpression(leftNodeType), new NodeTypeExpression(rightNodeType)));

        var nodeTypes = List.of(nodeType);

        var node1 = new SimpleNode(Map.of(), List.of("x"));
        var node2 = new SimpleNode(Map.of(), List.of("y"));
        var node3 = new SimpleNode(Map.of(), List.of("x", "z"));
        var node4 = new SimpleNode(Map.of(), List.of("y", "z"));
        var node5 = new SimpleNode(Map.of(), List.of("x", "y", "z"));

        var nodes_and_results = List.of(Pair.of(node1, 0), Pair.of(node2, 0), Pair.of(node3, 0),
                Pair.of(node4, 0), Pair.of(node5, 1));

        var macher = new AutomatonNodeTypeMatchingStrategy().prepareMatcher(nodeTypes);

        for (var node_res : nodes_and_results) {
            var res = macher.apply(node_res.getFirst()).toList();
            Assertions.assertEquals(node_res.getSecond(), res.size());
        }
    }

    @Test
    void testOptionalProperty() {
        var emailType = new NodeType("EmailType", Map.of("id", new Property("id", SimplePropertyType.STRING, true),
                "email_address", new Property("email_address", SimplePropertyType.STRING)), false, false,
                new LabelExpression<>("Email"));
        var emailNode = new SimpleNode(
                Map.of("id", SimplePropertyType.STRING, "email_address", SimplePropertyType.STRING),
                List.of("Email"));

        var matcher = new AutomatonNodeTypeMatchingStrategy().prepareMatcher(List.of(emailType));
        var res = matcher.apply(emailNode).toList();
        Assertions.assertEquals(1, res.size());
    }

    @Test
    void testOptionalTyping() {
        var nodeType = new NodeType("type", Map.of("prop", new Property("prop", SimplePropertyType.STRING, true)));
        var nodeEmpty = new SimpleNode(Map.of(), List.of());
        var nodeCorrect = new SimpleNode(Map.of("prop", SimplePropertyType.STRING), List.of());
        var nodeIncorrect = new SimpleNode(Map.of("prop", SimplePropertyType.INT), List.of());

        var matcher = new AutomatonNodeTypeMatchingStrategy().prepareMatcher(List.of(nodeType));

        var res1 = matcher.apply(nodeEmpty).toList();
        Assertions.assertEquals(1, res1.size());

        var res2 = matcher.apply(nodeCorrect).toList();
        Assertions.assertEquals(1, res2.size());

        var res3 = matcher.apply(nodeIncorrect).toList();
        Assertions.assertEquals(0, res3.size());
    }

    @Test
    void testLists() {
        var nodeType = new NodeType("type",
                Map.of("prop", new Property("prop", new ListPropertyType(SimplePropertyType.INT))));
        var node = new SimpleNode(Map.of("prop", new ListPropertyType(SimplePropertyType.INT)), List.of());

        var matcher = new AutomatonNodeTypeMatchingStrategy().prepareMatcher(List.of(nodeType));

        var res = matcher.apply(node).toList();
        Assertions.assertEquals(1, res.size());
    }
}
