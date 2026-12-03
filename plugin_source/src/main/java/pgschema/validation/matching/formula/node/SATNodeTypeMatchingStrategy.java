package pgschema.validation.matching.formula.node;

import pgschema.validation.matching.NodeTypeMatchingStrategy;
import pgschema.validation.matching.common.NodeTypePruner;
import pgschema.validation.matching.formula.hierarchy.HierarchyIterator;
import pgschema.validation.matching.formula.hierarchy.node.NodeTypeHierarchyCreator;
import pgschema.validation.schema.Node;
import pgschema.validation.schema.NodeType;

import java.util.*;
import java.util.stream.Stream;

public class SATNodeTypeMatchingStrategy implements NodeTypeMatchingStrategy {
    @Override
    public Stream<NodeType> match(Node node, Collection<NodeType> toMatch) {
        Stream<NodeType> prunedNodeTypes_ = new NodeTypePruner(toMatch, node)
                .prune();

        var prunedNodeTypes = prunedNodeTypes_.toList();
        return prunedNodeTypes.stream().filter(
                prunedNodeType -> this.isMatch(node,
                        prunedNodeType));
    }

    public boolean isMatch(Node node,
            NodeType rootPrunedNodeType) {
        var hierarchy = new NodeTypeHierarchyCreator().createHierarchy(List.of(rootPrunedNodeType));
        short numPathsToCreate = getNumPathsToCreate(node);

        var formulaVisitor = new FormulaCreatorNodeTypeExpressionVisitor(numPathsToCreate,
                node);

        var hierarchyIterator = new HierarchyIterator<>(hierarchy);
        while (hierarchyIterator.hasNext()) {
            var orphanType = hierarchyIterator.next();
            formulaVisitor.visitNodeType(orphanType);
        }

        // extract the model from the formulaVariables from formulaVisitor
        return new ModelBuilder(node, formulaVisitor.getVariables())
                .buildModel()
                .getSolver()
                .solve();
    }

    private short getNumPathsToCreate(Node node) {
        int numPathsToCreate = node.getLabels().size() + node.getProperties().size();
        if (numPathsToCreate > Short.MAX_VALUE) {
            throw new IllegalArgumentException("Too many properties & labels on the given node to match the node" +
                    "again given types; allowed number of combined properties and labels is %s, got %s".formatted(
                            Short.MAX_VALUE, numPathsToCreate));
        }
        return (short) numPathsToCreate;
    }
}
