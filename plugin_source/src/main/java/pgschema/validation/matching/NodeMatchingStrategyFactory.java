package pgschema.validation.matching;

import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import pgschema.validation.matching.automaton.node.AutomatonNodeTypeMatchingStrategy;
import pgschema.validation.matching.bruteforce.node.LazySimpleNodeTypeMatchingStrategy;
import pgschema.validation.matching.formula.node.SATNodeTypeMatchingStrategy;
import pgschema.validation.matching.formula2.node.CSPNodeTypeMatchingStrategy;

public enum NodeMatchingStrategyFactory {
    AUTOMATON(AutomatonNodeTypeMatchingStrategy::new),
    BRUTEFORCE(LazySimpleNodeTypeMatchingStrategy::new),
    SAT(SATNodeTypeMatchingStrategy::new),
    ILP(CSPNodeTypeMatchingStrategy::new);

    private final Supplier<NodeTypeMatchingStrategy> supplier;

    NodeMatchingStrategyFactory(Supplier<NodeTypeMatchingStrategy> supplier) {
        this.supplier = supplier;
    }

    public NodeTypeMatchingStrategy getStrategy() {
        return supplier.get();
    }

    public static NodeMatchingStrategyFactory fromString(String strategyName) {
        try {
            return NodeMatchingStrategyFactory.valueOf(strategyName.toUpperCase());
        } catch (IllegalArgumentException e) {
            String availableStrategies = Stream.of(NodeMatchingStrategyFactory.values())
                    .map(Enum::name)
                    .collect(Collectors.joining(", "));
            throw new IllegalArgumentException(
                    "Invalid Node Type Matching strategy: '" + strategyName + "'.\n Available strategies are: " + availableStrategies);
        }
    }

}
