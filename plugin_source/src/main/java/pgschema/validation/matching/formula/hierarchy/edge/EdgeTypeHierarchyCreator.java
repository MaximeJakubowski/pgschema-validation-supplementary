package pgschema.validation.matching.formula.hierarchy.edge;

import pgschema.validation.matching.formula.hierarchy.Hierarchy;
import pgschema.validation.matching.formula.hierarchy.node.NodeTypeHierarchyCreator;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.NodeType;

import java.util.AbstractMap;
import java.util.Map;

public class EdgeTypeHierarchyCreator {
    public Map.Entry<Map.Entry<Hierarchy<NodeType>, Hierarchy<NodeType>>, Hierarchy<EdgeType>>
    createHierarchies(EdgeType edgeType) {
        var visitor = new EdgeTypeHierarchyCreatorVisitor();
        visitor.visitEdgeType(edgeType);
        var edgeTypeHierarchy = new Hierarchy<>(visitor.getEdgeType2Successors());
        var leftEndpointTypeHierarchy = new NodeTypeHierarchyCreator().createHierarchy(visitor.getLeftEndpointNodeTypes());
        var rightEndpointTypeHierarchy = new NodeTypeHierarchyCreator().createHierarchy(visitor.getRightEndpointNodeTypes());
        return new AbstractMap.SimpleEntry<>(
                new AbstractMap.SimpleEntry<>(
                        leftEndpointTypeHierarchy,
                        rightEndpointTypeHierarchy
                ),
                edgeTypeHierarchy);
    }
}

