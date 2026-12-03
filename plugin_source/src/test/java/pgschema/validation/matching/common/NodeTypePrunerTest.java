package pgschema.validation.matching.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assertions;

import pgschema.validation.matching.SampleSchemaCreator;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.SimplePropertyType;
import pgschema.validation.schema.Property;
import pgschema.validation.schema.SimpleNode;
import pgschema.validation.schema.expression.*;

import java.util.*;
import java.util.stream.Collectors;

public class NodeTypePrunerTest {
    @Test
    public void checkNodeTypePruner_EmptyNodeTypesList() {
        var nodeTypes = new ArrayList<NodeType>();
        var node = new SimpleNode(Map.of(), List.of());
        var nodeTypePruner = new NodeTypePruner(nodeTypes, node);
        var prunedNodeTypes = nodeTypePruner.prune();
        Assertions.assertTrue(prunedNodeTypes.findAny().isEmpty());
    }

    @Test
    public void checkCustomerType() {
        var nodeTypes = SampleSchemaCreator.createTransactionNodeTypes();
        var node = new SimpleNode(
                Map.of("id", SimplePropertyType.INT, "name", SimplePropertyType.STRING),
                List.of("Customer", "Person"));

        var pruned = new NodeTypePruner(
                nodeTypes,
                node).prune().toList();
        Assertions.assertEquals(2, pruned.size());
        Assertions.assertEquals(pruned.stream().map(NodeType::name).collect(Collectors.toSet()),
                Set.of("customerType", "personType"));
    }

    @Test
    public void checkNodeTypePruner_SingleTypeList_PruneAll() {
        var nodeTypes = List.of(
                new NodeType(
                        "node type 1",
                        Map.of(
                                "property 1",
                                new Property(
                                        "property 1",
                                        SimplePropertyType.INT,
                                        false)),
                        false,
                        false,
                        EmptyExpression.getInstance()));
        var node = new SimpleNode(
                Map.of(),
                List.of());

        var nodeTypePruner = new NodeTypePruner(nodeTypes,
                node);
        var prunedNodeTypes = nodeTypePruner.prune();

        Assertions.assertTrue(prunedNodeTypes.findAny().isEmpty());
    }

    @Test
    public void checkNodeTypePruner_SingleLevelPrune() {
        var nodeTypes = List.of(
                new NodeType(
                        "node type 1",
                        Collections.emptyMap(),
                        false,
                        false,
                        new LabelExpression<>("label 1")),
                new NodeType(
                        "node type 2",
                        Map.of(
                                "property 1", new Property("property 1",
                                        SimplePropertyType.LONG,
                                        false),
                                "property 2", new Property("property 2",
                                        SimplePropertyType.FLOAT,
                                        true)),
                        false,
                        false,
                        new LabelExpression<>("label 2")));
        var node = new SimpleNode(
                Map.of(
                        "property 1", SimplePropertyType.INT),
                List.of("label 2"));

        var nodeTypePruner = new NodeTypePruner(nodeTypes,
                node);

        var prunedNodeTypes = nodeTypePruner.prune().toList();

        Assertions.assertEquals(1, prunedNodeTypes.size());

        Assertions.assertEquals(nodeTypes.get(1), prunedNodeTypes.get(0));
    }

    @Test
    public void checkNodeTypePruner_MultiLevelForestPrune() {
        var leafNode1 = new NodeType(
                "node type 3 - leaf",
                Map.of("Some bad property", new Property("Some bad property",
                        SimplePropertyType.INT, false)),
                false,
                false,
                new LabelExpression<>("label 1"));

        var childNode1 = new NodeType(
                "node type 2",
                Collections.emptyMap(),
                false,
                false,
                new AndExpression<>(
                        new LabelExpression<>("label 1"),
                        new NodeTypeExpression(
                                leafNode1)));
        var rootNode1 = new NodeType(
                "node type 1",
                Collections.emptyMap(),
                false,
                false,
                new XorExpression<>(new LabelExpression<>("label 1"),
                        new XorExpression<>(
                                new NodeTypeExpression(
                                        leafNode1),
                                new NodeTypeExpression(childNode1))));

        var nodeTypes = List.of(
                rootNode1,
                leafNode1,
                childNode1);
        var node = new SimpleNode(
                Map.of(
                        "property 1", SimplePropertyType.INT),
                List.of("label 1"));

        var nodeTypePruner = new NodeTypePruner(nodeTypes,
                node);

        var prunedNodeTypes = nodeTypePruner.prune().toList();

        Assertions.assertEquals(1, prunedNodeTypes.size());
        Assertions.assertEquals(new NodeType(
                "node type 1",
                Collections.emptyMap(),
                false,
                false,
                new LabelExpression<>("label 1")), prunedNodeTypes.get(0));
    }
}
