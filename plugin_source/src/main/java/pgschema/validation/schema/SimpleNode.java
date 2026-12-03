package pgschema.validation.schema;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.neo4j.graphdb.Label;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

@Getter
@AllArgsConstructor
public class SimpleNode implements Node {
    private Map<String, PropertyType> properties;
    private List<String> labels;

    public static SimpleNode of(org.neo4j.graphdb.Node node) {
        return new SimpleNode(
                node.getAllProperties().entrySet().stream().collect(Collectors.toMap(
                        Map.Entry::getKey,
                        property -> PropertyTypeFactory.of(property.getValue()))),
                StreamSupport.stream(node.getLabels().spliterator(), false).map(
                        Label::name).toList());
    }
}
