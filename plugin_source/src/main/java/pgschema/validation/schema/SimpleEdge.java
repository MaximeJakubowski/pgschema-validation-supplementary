package pgschema.validation.schema;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Getter
@AllArgsConstructor
public class SimpleEdge implements Edge {
    private Map<String, PropertyType> properties;
    private List<String> labels;
    private SimpleNode leftNode;
    private SimpleNode rightNode;

    public static SimpleEdge of(org.neo4j.graphdb.Relationship edge) {
        return new SimpleEdge(
                edge.getAllProperties().entrySet().stream().collect(
                        Collectors.toMap(
                                Map.Entry::getKey,
                                property -> PropertyTypeFactory.of(property.getValue()))),
                List.of(edge.getType().name()),
                SimpleNode.of(edge.getStartNode()),
                SimpleNode.of(edge.getEndNode()));
    }

    @Override
    public Node getLeftNode() {
        return leftNode;
    }

    @Override
    public Node getRightNode() {
        return rightNode;
    }
}
