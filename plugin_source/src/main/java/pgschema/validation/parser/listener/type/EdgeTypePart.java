package pgschema.validation.parser.listener.type;

import pgschema.validation.parser.listener.DependencyItem;
import pgschema.validation.parser.listener.expression.ExprPart;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.Property;

import java.util.HashSet;
import java.util.Set;

public class EdgeTypePart implements DependencyItem {
    public String name;
    public boolean areMiddlePropertiesOpen;
    public boolean areMiddleLabelsOpen;
    public NodeTypePart nodeType1;
    public NodeTypePart nodeType2;
    public Set<Property> properties;
    public ExprPart<EdgeType> partialExpression;

    public EdgeTypePart() {
        properties = new HashSet<>();
        nodeType1 = null;
        nodeType2 = null;
        areMiddlePropertiesOpen = false;
        areMiddleLabelsOpen = false;
    }

    public EdgeType toEdgeType(Set<NodeType> nodeTypes, Set<EdgeType> edgeTypes) {
        return new EdgeType(
                name,
                areMiddlePropertiesOpen,
                areMiddleLabelsOpen,
                nodeType1.toNodeType(nodeTypes),
                nodeType2.toNodeType(nodeTypes),
                properties,
                partialExpression.getExpression(edgeTypes)
        );
    }

    public void addNode(NodeTypePart nodeTypePart) {
        if (nodeType1 == null) {
            this.nodeType1 = nodeTypePart;
        } else {
            this.nodeType2 = nodeTypePart;
        }
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Set<String> getReferences() {
        // Note that we do not need to think about the node references, they have all been resolved
        return partialExpression.getAllReferences();
    }
}
