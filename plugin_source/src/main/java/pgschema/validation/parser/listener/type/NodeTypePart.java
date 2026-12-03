package pgschema.validation.parser.listener.type;

import pgschema.validation.parser.listener.DependencyItem;
import pgschema.validation.parser.listener.expression.ExprPart;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Property;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class NodeTypePart implements DependencyItem, Cloneable {
    public String name;
    public Map<String, Property> properties;
    public boolean arePropertiesOpen;
    public boolean areLabelsOpen;
    public ExprPart<NodeType> partialExpression;
    public Set<NodeTypePart> nodes;

    public NodeTypePart() {
        nodes = new HashSet<>();
        properties = new HashMap<>();
        areLabelsOpen = false;
        arePropertiesOpen = false;
    }

    public NodeType toNodeType(Set<NodeType> typeNames) {
//        var allProperties = this.resolveProperties();
        return new NodeType(
                name,
                properties,
                arePropertiesOpen,
                areLabelsOpen,
                partialExpression.getExpression(typeNames)
        );
    }

    private Map<String, Property> resolveProperties() {
        var properties = new HashMap<String, Property>();
        for (NodeTypePart node : this.nodes) {
            var nodeProperties = node.resolveProperties();
            for (String key : nodeProperties.keySet()) {
                properties.put(key, nodeProperties.get(key));
            }
        }
        for (String key : this.properties.keySet()) {
            properties.put(key, this.properties.get(key));
        }
        return properties;
    }

    @Override
    public NodeTypePart clone() {
        try {
            NodeTypePart clone = (NodeTypePart) super.clone();
            // TODO: copy mutable state here, so the clone can't change the internals of the original
            return clone;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError();
        }
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Set<String> getReferences() {
        return partialExpression.getAllReferences();
    }


//    public static NodeTypeOpen fromNodeType(NodeType n) {
//        var no = new NodeTypeOpen();
//        no.nodeName = n.name();
//        no.properties = n.labelPropertySpec().properties();
//        no.arePropertiesOpen = n.labelPropertySpec().arePropertiesOpen();
//        no.areLabelsOpen = n.labelPropertySpec().areLabelsOpen();
//        no.expression = n.expression();
//        return no;
//    }
}
