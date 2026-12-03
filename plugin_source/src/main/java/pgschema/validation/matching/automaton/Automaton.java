package pgschema.validation.matching.automaton;

import org.jgrapht.alg.util.Pair;

import pgschema.validation.schema.expression.*;

import java.util.*;

public abstract class Automaton<T, R> {
    private final int endState;
    private final Vector<HashSet<TransitionObject>> transitions = new Vector<>();
    protected final LookupTable lookupTable;

    public abstract T getGraphObjectType();

    protected abstract Pair<Integer, Vector<Pair<Integer, TransitionObject>>> buildIntermediateRepresentation(
            Integer stateCounter, Expression<T> expression);

    protected abstract int[] constructBitVector(R graphObject);

    protected abstract boolean[] constructBitMask(boolean areLabelsOpen, boolean arePropertiesOpen,
            boolean areLeftNodeLabelsOpen, boolean areLeftNodePropertiesOpen,
            boolean areRightNodeLabelsOpen, boolean areRightNodePropertiesOpen);

    public Automaton(Expression<T> expression, LookupTable lookupTable) {
        this.lookupTable = lookupTable;

        var intermediateRepresentation = buildIntermediateRepresentation(0, expression);

        this.endState = intermediateRepresentation.getFirst();
        for (int i = 0; i < intermediateRepresentation.getFirst(); i++) {
            this.transitions.add(new HashSet<>());
        }

        for (var transition : intermediateRepresentation.getSecond()) {
            int index = transition.getFirst();
            var transitionObject = transition.getSecond();

            if (index >= this.transitions.size()) {
                throw new RuntimeException("Transition index out of bounds: " + index
                        + " for state size: " + this.transitions.size());
            }

            this.transitions.get(index).add(transitionObject);
        }
    }

    private boolean checkIfPathIsClosed(Integer startState,
            HashMap<Integer, Pair<Integer, TransitionObject>> parents, int[] bitVector) {
        var collectedBitVector = new int[lookupTable.getSize()];
        var state = startState;
        var areLabelsOpen = false;
        var arePropertiesOpen = false;
        var areLeftNodeLabelsOpen = false;
        var areLeftNodePropertiesOpen = false;
        var areRightNodeLabelsOpen = false;
        var areRightNodePropertiesOpen = false;
        while (parents.containsKey(state)) {
            var parent = parents.get(state);
            state = parent.getFirst();
            var transitionObject = parent.getSecond();

            areLabelsOpen |= transitionObject.areLabelsOpen;
            arePropertiesOpen |= transitionObject.arePropertiesOpen;
            areLeftNodeLabelsOpen |= transitionObject.areLeftNodeLabelsOpen;
            areLeftNodePropertiesOpen |= transitionObject.areLeftNodePropertiesOpen;
            areRightNodeLabelsOpen |= transitionObject.areRightNodeLabelsOpen;
            areRightNodePropertiesOpen |= transitionObject.areRightNodePropertiesOpen;

            collectedBitVector[transitionObject.position] = transitionObject.isOptional
                    ? bitVector[transitionObject.position] & transitionObject.encoding
                    : transitionObject.encoding;
        }

        boolean result = true;
        var bitMask = constructBitMask(areLabelsOpen, arePropertiesOpen, areLeftNodeLabelsOpen,
                areLeftNodePropertiesOpen, areRightNodeLabelsOpen, areRightNodePropertiesOpen);
        for (int i = 0; i < bitVector.length && result; i++) {
            var condition1 = ((bitVector[i] & collectedBitVector[i]) == collectedBitVector[i]);
            var condition2 = !(bitVector[i] != 0 && collectedBitVector[i] == 0);
            var summaryCondition = bitMask[i] || (condition1 && condition2);

            result = result && summaryCondition;
        }

        return result;
    }

    public boolean matches(R graphObject) {
        var stack = new ArrayDeque<>(List.of(0));
        var parents = new HashMap<Integer, Pair<Integer, TransitionObject>>();
        var bitVector = constructBitVector(graphObject);

        while (!stack.isEmpty()) {
            int currentState = stack.pop();
            if (currentState == this.endState)
                if (checkIfPathIsClosed(currentState, parents, bitVector))
                    return true;

            if (currentState < this.transitions.size()) {
                for (var transition : this.transitions.get(currentState)) {
                    if (transition.isOptional
                            || (bitVector[transition.position] & transition.encoding) == transition.encoding) {
                        stack.push(transition.nextState);
                        parents.put(transition.nextState, Pair.of(currentState, transition));
                    }
                }
            }
        }

        return false;
    }
}
