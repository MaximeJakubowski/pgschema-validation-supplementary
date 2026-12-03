package pgschema.validation.matching;

import pgschema.validation.matching.automaton.edge.AutomatonEdgeTypeMatchingStrategy;
import pgschema.validation.matching.bruteforce.edge.LazySimpleEdgeTypeMatchingStrategy;
import pgschema.validation.matching.formula.edge.SATEdgeTypeMatchingStrategy;
import pgschema.validation.matching.formula2.edge.CSPEdgeTypeMatchingStrategy;

import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public enum EdgeMatchingStrategyFactory {
    AUTOMATON(AutomatonEdgeTypeMatchingStrategy::new),
    BRUTEFORCE(LazySimpleEdgeTypeMatchingStrategy::new),
    SAT(SATEdgeTypeMatchingStrategy::new),
    ILP(CSPEdgeTypeMatchingStrategy::new);

    private final Supplier<EdgeTypeMatchingStrategy> supplier;

    EdgeMatchingStrategyFactory(Supplier<EdgeTypeMatchingStrategy> supplier) {
        this.supplier = supplier;
    }

    public EdgeTypeMatchingStrategy getStrategy() {
        return supplier.get();
    }

    public static EdgeMatchingStrategyFactory fromString(String strategyName) {
        try {
            return EdgeMatchingStrategyFactory.valueOf(strategyName.toUpperCase());
        } catch (IllegalArgumentException e) {
            String availableStrategies = Stream.of(EdgeMatchingStrategyFactory.values())
                    .map(Enum::name)
                    .collect(Collectors.joining(", "));
            throw new IllegalArgumentException(
                    "Invalid Edge Type Matching strategy: '" + strategyName + "'.\n Available strategies are: "
                            + availableStrategies);
        }
    }

}
