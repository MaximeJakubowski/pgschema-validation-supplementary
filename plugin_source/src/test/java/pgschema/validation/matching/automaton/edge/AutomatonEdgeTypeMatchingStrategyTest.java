package pgschema.validation.matching.automaton.edge;

import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.common.EdgeTypeMatchingStrategyTest;

public class AutomatonEdgeTypeMatchingStrategyTest extends EdgeTypeMatchingStrategyTest {
    private final EdgeTypeMatchingStrategy edgeTypeMatchingStrategy = new AutomatonEdgeTypeMatchingStrategy();

    @Override
    protected EdgeTypeMatchingStrategy getEdgeTypeMatchingStrategy() {
        return edgeTypeMatchingStrategy;
    }
}
