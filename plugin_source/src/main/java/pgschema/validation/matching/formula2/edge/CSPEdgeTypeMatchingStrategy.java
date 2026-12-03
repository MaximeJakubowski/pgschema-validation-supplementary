package pgschema.validation.matching.formula2.edge;

import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.common.EdgeTypePruner;
import pgschema.validation.matching.formula.hierarchy.HierarchyIterator;
import pgschema.validation.matching.formula.hierarchy.edge.EdgeTypeHierarchyCreator;
import pgschema.validation.schema.Edge;
import pgschema.validation.schema.EdgeType;

import java.util.Collection;
import java.util.stream.Stream;

public class CSPEdgeTypeMatchingStrategy implements EdgeTypeMatchingStrategy {
    private final boolean prune;

    public CSPEdgeTypeMatchingStrategy(boolean prune) {
        this.prune = prune;
    }

    public CSPEdgeTypeMatchingStrategy() {
        this.prune = true;
    }

    @Override
    public Stream<EdgeType> match(Edge edge, Collection<EdgeType> toMatch) {
        Collection<EdgeType> edgeTypes;
        if (prune) {
            edgeTypes = new EdgeTypePruner(
                    edge, toMatch).prune().toList();
        } else {
            edgeTypes = toMatch;
        }

        return edgeTypes.stream().filter(
                prunedEdgeType -> this.isMatch(edge, prunedEdgeType));
    }

    public boolean isMatch(Edge edge,
            EdgeType prunedEdgeType) {
        // first, create edge hierarchy
        // and also create node hierarchy
        // we'll first have to visit edges (including their endpoint expressions)
        // and then visit node types
        var hierarchies = new EdgeTypeHierarchyCreator().createHierarchies(
                prunedEdgeType);
        var leftEndpointHierarchy = hierarchies.getKey().getKey();
        var rightEndpointHierarchy = hierarchies.getKey().getValue();
        var edgeTypeHierarchy = hierarchies.getValue();

        short numPathsToCreateLeftEndpoint = getNumPathsToCreateForLeftEndpoint(edge);
        short numPathsToCreateRightEndpoint = getNumPathsToCreateForRightEndpoint(edge);
        short numPathsToCreateEdge = getNumPathsToCreateForEdge(edge);

        var edgeTypeFormulaVisitor = new FormulaCreatorEdgeTypeExpressionVisitor(
                numPathsToCreateEdge,
                numPathsToCreateLeftEndpoint,
                numPathsToCreateRightEndpoint,
                edge);

        // now, visit the edge type hierarchy
        var hierarchyIterator = new HierarchyIterator<>(edgeTypeHierarchy);
        while (hierarchyIterator.hasNext()) {
            var orphanType = hierarchyIterator.next();
            edgeTypeFormulaVisitor.visitEdgeType(orphanType);
        }

        // then, visit the left ep hierarchy
        var leftEndpointhierarchyIterator = new HierarchyIterator<>(leftEndpointHierarchy);
        while (leftEndpointhierarchyIterator.hasNext()) {
            var orphanType = leftEndpointhierarchyIterator.next();
            edgeTypeFormulaVisitor.getLeftEndpointVisitor().visitNodeType(orphanType);
        }

        // then, visit the right ep hierarchy
        var rightEndpointhierarchyIterator = new HierarchyIterator<>(rightEndpointHierarchy);
        while (rightEndpointhierarchyIterator.hasNext()) {
            var orphanType = rightEndpointhierarchyIterator.next();
            edgeTypeFormulaVisitor.getRightEndpointVisitor().visitNodeType(orphanType);
        }

        // extract the model from formula variables from all formula visitors
        var modelBuilder = new ModelBuilder(edgeTypeFormulaVisitor.getVariables().getFormulaModel(),
                edge);

        var model = modelBuilder
                .addEdgeTypeVariables(edgeTypeFormulaVisitor.getVariables())
                .addLeftNodeTypeVariables(
                        edgeTypeFormulaVisitor.getLeftEndpointVisitor().getVariables())
                .addRightNodeTypeVariables(
                        edgeTypeFormulaVisitor.getRightEndpointVisitor().getVariables())
                .build();

        return model.getSolver().solve();
    }

    private short getNumPathsToCreateForLeftEndpoint(Edge edge) {
        int numPathsToCreate = edge.getLeftNode().getLabels().size()
                + edge.getLeftNode().getProperties().size();

        if (numPathsToCreate > Short.MAX_VALUE) {
            throw new IllegalArgumentException("Too many properties & labels on the given edge" +
                    "(and its endpoints) to match the edge" +
                    "again given types; allowed number of combined properties and labels is %s, got %s".formatted(
                            Short.MAX_VALUE, numPathsToCreate));
        }

        return (short) numPathsToCreate;
    }

    private short getNumPathsToCreateForRightEndpoint(Edge edge) {
        int numPathsToCreate = edge.getRightNode().getLabels().size()
                + edge.getRightNode().getProperties().size();

        if (numPathsToCreate > Short.MAX_VALUE) {
            throw new IllegalArgumentException("Too many properties & labels on the given edge" +
                    "(and its endpoints) to match the edge" +
                    "again given types; allowed number of combined properties and labels is %s, got %s".formatted(
                            Short.MAX_VALUE, numPathsToCreate));
        }

        return (short) numPathsToCreate;
    }

    private short getNumPathsToCreateForEdge(Edge edge) {
        int numPathsToCreate = edge.getLabels().size()
                + edge.getProperties().size();

        if (numPathsToCreate > Short.MAX_VALUE) {
            throw new IllegalArgumentException("Too many properties & labels on the given edge" +
                    "(and its endpoints) to match the edge" +
                    "again given types; allowed number of combined properties and labels is %s, got %s".formatted(
                            Short.MAX_VALUE, numPathsToCreate));
        }

        return (short) numPathsToCreate;
    }
}
