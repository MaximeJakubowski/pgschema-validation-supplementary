package pgschema.validation.matching.formula2.edge;

import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.common.EdgeTypeMatchingStrategyTest;

public class CSPEdgeTypeMatchingStrategyTest extends EdgeTypeMatchingStrategyTest {
    private final EdgeTypeMatchingStrategy edgeTypeMatchingStrategy = new CSPEdgeTypeMatchingStrategy();

    @Override
    protected EdgeTypeMatchingStrategy getEdgeTypeMatchingStrategy() {
        return edgeTypeMatchingStrategy;
    }
}
