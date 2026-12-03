package pgschema.validation.matching.formula.edge.simple;

import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.common.EdgeTypeMatchingStrategyTest;
import pgschema.validation.matching.formula.edge.SATEdgeTypeMatchingStrategy;

public class SATEdgeTypeMatchingStrategyTest extends EdgeTypeMatchingStrategyTest {
    private final EdgeTypeMatchingStrategy edgeTypeMatchingStrategy = new SATEdgeTypeMatchingStrategy();

    @Override
    protected EdgeTypeMatchingStrategy getEdgeTypeMatchingStrategy() {
        return edgeTypeMatchingStrategy;
    }
}
