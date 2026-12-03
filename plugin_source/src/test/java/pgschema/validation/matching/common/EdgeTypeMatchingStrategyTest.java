package pgschema.validation.matching.common;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.SampleSchemaCreator;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Property;
import pgschema.validation.schema.SimpleEdge;
import pgschema.validation.schema.SimpleNode;
import pgschema.validation.schema.SimplePropertyType;
import pgschema.validation.schema.expression.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

abstract public class EdgeTypeMatchingStrategyTest {
    protected abstract EdgeTypeMatchingStrategy getEdgeTypeMatchingStrategy();

    @Test
    void testSimpleSingleLabelEdgeDifferentNodesWithNodeInheritance() {
        var edgeTypes = SampleSchemaCreator.createTransactionSchema().edgeTypes();
        var edge = new SimpleEdge(
                Collections.emptyMap(),
                List.of("owns"),
                new SimpleNode(
                        Map.of("id",
                                SimplePropertyType.INT,
                                "name",
                                SimplePropertyType.STRING),
                        List.of("Customer", "Person")),
                new SimpleNode(
                        Map.of(
                                "id",
                                SimplePropertyType.INT),
                        List.of("Account")));

        var matched = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(1, matched.size());
        Assertions.assertEquals("ownsType", matched.get(0).name());
    }

    @Test
    void testEmptyEdge() {
        var edgeTypes = SampleSchemaCreator.createTransactionSchema().edgeTypes();
        var edge = new SimpleEdge(
                Collections.emptyMap(),
                List.of(),
                new SimpleNode(
                        Map.of(),
                        List.of()),
                new SimpleNode(
                        Map.of(),
                        List.of()));

        var matched = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(0, matched.size());
    }

    @Test
    void testMmlkgOpenPropertiesAndLabelsEdge() {
        var edgeTypes = SampleSchemaCreator.createMmlkgSchema().edgeTypes();
        var edge = new SimpleEdge(
                Map.of(),
                List.of("HAS"),
                new SimpleNode(
                        Map.of(
                                "value",
                                SimplePropertyType.STRING),
                        List.of("GraphMetaData")),
                new SimpleNode(
                        Map.of(
                                "value",
                                SimplePropertyType.STRING),
                        List.of("creator")));

        var matched = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(2, matched.size());
        Assertions.assertEquals(Set.of("has edge type", "all open edge type"),
                matched.stream().map(EdgeType::name).collect(Collectors.toSet()));
    }

    @Test
    void testXorEdge_Negative() {
        var edgeTypes = List.of(
                new EdgeType(
                        "edge type 1",
                        new NodeType(
                                "node type 1", Map.of()),
                        new NodeType("node type 2", Map.of()),
                        new XorExpression<>(
                                new LabelExpression<>("label 1"),
                                new LabelExpression<>("label 2"))));

        var edge = new SimpleEdge(
                Collections.emptyMap(),
                List.of("label 1", "label 2"),
                new SimpleNode(
                        Map.of(),
                        List.of()),
                new SimpleNode(
                        Map.of(),
                        List.of()));

        var matched = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(0, matched.size());
    }

    @Test
    void testXorEdgeNodes_Negative() {
        var edgeTypes = List.of(
                new EdgeType(
                        "edge type 1",
                        new NodeType(
                                "node type 1", Map.of()),
                        new NodeType("node type 2", Map.of()),
                        new XorExpression<>(
                                new EdgeTypeExpression(
                                        new EdgeType(
                                                "name",
                                                new NodeType(
                                                        "node type 1",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.INT, false))),
                                                new NodeType(
                                                        "node type 2",
                                                        Map.of()),
                                                EmptyExpression.getInstance())),
                                new EdgeTypeExpression(
                                        new EdgeType(
                                                "name",
                                                new NodeType(
                                                        "node type 3",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.FLOAT, false))),
                                                new NodeType(
                                                        "node type 4",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.INT, false))),
                                                EmptyExpression.getInstance())))));

        var edge = new SimpleEdge(
                Map.of(),
                List.of(),
                new SimpleNode(
                        Map.of(
                                "property 1", SimplePropertyType.INT),
                        List.of()),
                new SimpleNode(
                        Map.of(
                                "property 1", SimplePropertyType.INT),
                        List.of()));

        var matchedEdgeTypes = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(0, matchedEdgeTypes.size());
    }

    @Test
    void testXorEdgeNodes_Positive() {
        var edgeTypes = List.of(
                new EdgeType(
                        "edge type 1",
                        new NodeType(
                                "node type 1", Map.of()),
                        new NodeType("node type 2", Map.of()),
                        new XorExpression<>(
                                new EdgeTypeExpression(
                                        new EdgeType(
                                                "name",
                                                new NodeType(
                                                        "node type 3",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.INT, false))),
                                                new NodeType(
                                                        "node type 4",
                                                        Map.of()),
                                                EmptyExpression.getInstance())),
                                new EdgeTypeExpression(
                                        new EdgeType(
                                                "name",
                                                new NodeType(
                                                        "node type 5",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.LONG, false))),
                                                new NodeType(
                                                        "node type 6",
                                                        Map.of("property 1", new Property("property 1",
                                                                SimplePropertyType.INT, false))),
                                                EmptyExpression.getInstance())))));

        var edge = new SimpleEdge(
                Map.of(),
                List.of(),
                new SimpleNode(
                        Map.of(
                                "property 1", SimplePropertyType.INT),
                        List.of()),
                new SimpleNode(
                        Map.of(
                                "property 1", SimplePropertyType.INT),
                        List.of()));

        var matchedEdgeTypes = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(1, matchedEdgeTypes.size());
        Assertions.assertEquals("edge type 1", matchedEdgeTypes.get(0).name());
    }

    @Test
    void testXorEdge_Positive() {
        var edgeTypes = List.of(
                new EdgeType(
                        "edge type 1",
                        new NodeType(
                                "node type 1", Map.of()),
                        new NodeType("node type 2", Map.of()),
                        new XorExpression<>(
                                new LabelExpression<>("label 1"),
                                new LabelExpression<>("label 2"))));

        var edge = new SimpleEdge(
                Collections.emptyMap(),
                List.of("label 2"),
                new SimpleNode(
                        Map.of(),
                        List.of()),
                new SimpleNode(
                        Map.of(),
                        List.of()));

        var matched = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(1, matched.size());
        Assertions.assertEquals("edge type 1", matched.get(0).name());
    }

    @Test
    void testComplexHierarchy() {
        var edge = new SimpleEdge(
                Map.of(),
                List.of("Label2", "Label4", "Label6", "Label7"),
                new SimpleNode(
                        Map.of(
                                "left node int", SimplePropertyType.INT),
                        List.of("Label Node Left 1", "Label Node Left 2")),
                new SimpleNode(
                        Map.of(
                                "right node float", SimplePropertyType.FLOAT),
                        List.of("Label Node Right 1", "Label Node Right 2")));

        var edgeType8 = new EdgeType(
                "EdgeType8",
                new NodeType("node type 8 left",
                        List.of(new Property("left node int", SimplePropertyType.LONG)),
                        List.of("Label Node Left 1", "Label Node Left 2")),
                new NodeType("node type 8 right",
                        List.of(new Property("right node float", SimplePropertyType.FLOAT)),
                        List.of("Label Node Right 1", "Label Node Right 2", "INVALID LABEL!!!!!")),
                EmptyExpression.getInstance());

        var edgeType6 = new EdgeType(
                "EdgeType6",
                new NodeType("node type 6 left",
                        List.of(),
                        List.of()),
                new NodeType("node type 6 right",
                        Map.of(),
                        false,
                        false,
                        new XorExpression<>(
                                new LabelExpression<>("INVALID LABEL!"),
                                new NodeTypeExpression(
                                        new NodeType("node type covering left node int",
                                                List.of(new Property(
                                                        "right node float", SimplePropertyType.FLOAT)),
                                                List.of())))),
                new LabelExpression<>("Label6"));

        var edgeType7 = new EdgeType(
                "EdgeType7",
                new NodeType("node type 7 left",
                        Map.of(),
                        false,
                        false,
                        new AndExpression<NodeType>(
                                new NodeTypeExpression(
                                        new NodeType("node type covering left node int",
                                                List.of(new Property(
                                                        "left node int", SimplePropertyType.LONG)),
                                                List.of())),
                                EmptyExpression.getInstance())),
                new NodeType("node type 7 right",
                        List.of(),
                        List.of()),
                new LabelExpression<>("Label7"));

        var edgeType5 = new EdgeType(
                "EdgeType5",
                new NodeType("node type 5 left",
                        List.of(),
                        List.of()),
                new NodeType("node type 5 right",
                        List.of(),
                        List.of()),
                new AndExpression<>(
                        new EdgeTypeExpression(edgeType6),
                        new EdgeTypeExpression(edgeType7)));

        var edgeType4 = new EdgeType(
                "EdgeType4",
                new NodeType("node type 4 left",
                        List.of(),
                        List.of("Label Node Left 1", "Label Node Left 2")),
                new NodeType("node type 4 right",
                        List.of(),
                        List.of()),
                new LabelExpression<>("Label4"));

        var edgeType2 = new EdgeType(
                "EdgeType2",
                new NodeType("node type 2 left",
                        List.of(),
                        List.of()),
                new NodeType("node type 2 right",
                        List.of(),
                        List.of("Label Node Right 1", "Label Node Right 2")),
                new LabelExpression<>("Label2"));

        var edgeType3 = new EdgeType(
                "EdgeType3",
                new NodeType("node type 3 left",
                        List.of(),
                        List.of()),
                new NodeType("node type 3 right",
                        List.of(),
                        List.of("Label Node Right 1", "Label Node Right 2")),
                new LabelExpression<>("Label3"));

        var rootEdgeType = new EdgeType(
                "edgeType1",
                new NodeType(
                        "empty"),
                new NodeType("empty2"),
                new AndExpression<>(
                        new AndExpression<>(
                                new XorExpression<>(
                                        new EdgeTypeExpression(edgeType2),
                                        new EdgeTypeExpression(edgeType3)),
                                new EdgeTypeExpression(edgeType4)),
                        new AndExpression<>(
                                new XorExpression<>(
                                        new EdgeTypeExpression(edgeType5),
                                        new EdgeTypeExpression(edgeType6)),
                                new XorExpression<>(
                                        new EdgeTypeExpression(edgeType7),
                                        new EdgeTypeExpression(edgeType8)))));

        var edgeTypes = List.of(
                edgeType2,
                edgeType3,
                edgeType4,
                edgeType5,
                edgeType6,
                edgeType7,
                edgeType8,
                rootEdgeType);

        var matchedEdgeTypes = getEdgeTypeMatchingStrategy().match(
                edge,
                edgeTypes).toList();

        Assertions.assertEquals(1, matchedEdgeTypes.size());
        Assertions.assertEquals("edgeType1", matchedEdgeTypes.get(0).name());
    }
}
