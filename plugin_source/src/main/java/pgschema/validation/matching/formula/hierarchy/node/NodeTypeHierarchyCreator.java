package pgschema.validation.matching.formula.hierarchy.node;

import pgschema.validation.matching.formula.hierarchy.Hierarchy;
import pgschema.validation.matching.formula.hierarchy.HierarchyCreator;
import pgschema.validation.schema.NodeType;

import java.util.Collection;

public class NodeTypeHierarchyCreator implements HierarchyCreator<NodeType> {
    @Override
    public Hierarchy<NodeType> createHierarchy(Collection<NodeType> elems) {
        var visitor = new NodeTypeHierarchyCreatorVisitor();
        for (var elem : elems) {
            visitor.visitNodeType(elem);
        }
        return new Hierarchy<>(visitor.getNodeType2Successors());
    }
}
