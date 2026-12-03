package pgschema.validation.matching.automaton.edge;

import org.jgrapht.alg.util.Pair;
import pgschema.validation.matching.automaton.Automaton;
import pgschema.validation.matching.automaton.LookupTable;
import pgschema.validation.matching.automaton.TransitionObject;
import pgschema.validation.schema.*;
import pgschema.validation.schema.expression.*;

import java.util.*;

public class AutomatonEdge extends Automaton<EdgeType, Edge> {
    private final EdgeType edgeType;

    public AutomatonEdge(EdgeType edgeType, LookupTable lookupTable) {
        super(new EdgeTypeExpression(edgeType), lookupTable);
        this.edgeType = edgeType;
    }

    @Override
    public EdgeType getGraphObjectType() {
        return this.edgeType;
    }

    private Pair<Integer, Vector<Pair<Integer, TransitionObject>>> buildIntermediateRepresentationForEdgesNodes(
            Integer stateCounter, Expression<NodeType> expression, boolean isLeft) {
        if (expression instanceof EmptyExpression) {
            return Pair.of(stateCounter, new Vector<>());
        }

        if (expression instanceof PointerExpression<NodeType> pointerExpression) {
            var properties = pointerExpression.getPointee().labelPropertySpec().properties();
            var transitions = new Vector<Pair<Integer, TransitionObject>>();
            var areLabelsOpen = pointerExpression.getPointee().labelPropertySpec().areLabelsOpen();
            var arePropertiesOpen = pointerExpression.getPointee().labelPropertySpec().arePropertiesOpen();
            if (areLabelsOpen || arePropertiesOpen) {
                transitions.add(Pair.of(stateCounter, new TransitionObject(stateCounter + 1,
                        areLabelsOpen, arePropertiesOpen, isLeft)));
                stateCounter += 1;
            }

            for (var val : properties.values()) {
                var encoding = lookupTable.getPropertyEncoding(val.type());
                var position = lookupTable.getPositionPropertyNode(val.name(), isLeft);
                transitions.add(Pair.of(stateCounter,
                        new TransitionObject(stateCounter + 1, position, encoding, val.isOptional())));
                stateCounter += 1;
            }

            var state = buildIntermediateRepresentationForEdgesNodes(stateCounter,
                    pointerExpression.getPointee().expression(), isLeft);
            transitions.addAll(state.getSecond());

            return Pair.of(state.getFirst(), transitions);
        }

        if (expression instanceof LabelExpression<NodeType> labelExpression) {
            var label = labelExpression.getLabel();
            var position = lookupTable.getPositionLabelNode(label, isLeft);
            var transitions = new Vector<Pair<Integer, TransitionObject>>();
            transitions.add(
                    Pair.of(stateCounter, new TransitionObject(stateCounter + 1, position, 1)));
            return Pair.of(stateCounter + 1, transitions);
        }

        if (expression instanceof AndExpression<NodeType> andExpression) {
            var state1 = buildIntermediateRepresentationForEdgesNodes(stateCounter,
                    andExpression.getExp1(), isLeft);
            var state2 = buildIntermediateRepresentationForEdgesNodes(state1.getFirst(),
                    andExpression.getExp2(), isLeft);

            var transitions = new Vector<>(state1.getSecond());
            transitions.addAll(state2.getSecond());

            return Pair.of(state2.getFirst(), transitions);
        }

        if (expression instanceof XorExpression<NodeType> xorExpression) {
            var state1 = buildIntermediateRepresentationForEdgesNodes(stateCounter + 1,
                    xorExpression.getExp1(), isLeft);
            var state2 = buildIntermediateRepresentationForEdgesNodes(state1.getFirst() + 1,
                    xorExpression.getExp2(), isLeft);

            var transitions = new Vector<>(state1.getSecond());
            transitions.addAll(state2.getSecond());
            transitions.addAll(List.of(
                    Pair.of(stateCounter, new TransitionObject(stateCounter + 1)),
                    Pair.of(stateCounter, new TransitionObject(state1.getFirst() + 1)),
                    Pair.of(state1.getFirst(), new TransitionObject(state2.getFirst() + 1)),
                    Pair.of(state2.getFirst(), new TransitionObject(state2.getFirst() + 1))));

            return Pair.of(state2.getFirst() + 1, transitions);
        }

        return Pair.of(stateCounter, new Vector<>());
    }

    @Override
    protected Pair<Integer, Vector<Pair<Integer, TransitionObject>>> buildIntermediateRepresentation(
            Integer stateCounter, Expression<EdgeType> expression) {

        if (expression instanceof EmptyExpression) {
            return Pair.of(stateCounter, new Vector<>());
        }

        if (expression instanceof PointerExpression<EdgeType> pointerExpression) {
            var properties = pointerExpression.getPointee().labelPropertySpec().properties();
            var transitions = new Vector<Pair<Integer, TransitionObject>>();
            var areLabelsOpen = pointerExpression.getPointee().labelPropertySpec().areLabelsOpen();
            var arePropertiesOpen = pointerExpression.getPointee().labelPropertySpec().arePropertiesOpen();
            if (areLabelsOpen || arePropertiesOpen) {
                transitions.add(Pair.of(stateCounter,
                        new TransitionObject(stateCounter + 1, areLabelsOpen, arePropertiesOpen)));
                stateCounter += 1;
            }

            for (var val : properties.values()) {
                var encoding = lookupTable.getPropertyEncoding(val.type());
                var position = lookupTable.getPositionPropertyEdge(val.name());
                transitions.add(Pair.of(stateCounter,
                        new TransitionObject(stateCounter + 1, position, encoding, val.isOptional())));
                stateCounter += 1;
            }

            var leftNodeState = buildIntermediateRepresentationForEdgesNodes(stateCounter,
                    pointerExpression.getPointee().endpoint1Expr(), true);
            transitions.addAll(leftNodeState.getSecond());
            var rightNodeState = buildIntermediateRepresentationForEdgesNodes(leftNodeState.getFirst(),
                    pointerExpression.getPointee().endpoint2Expr(), false);
            transitions.addAll(rightNodeState.getSecond());

            var state = buildIntermediateRepresentation(rightNodeState.getFirst(),
                    pointerExpression.getPointee().expression());
            transitions.addAll(state.getSecond());

            return Pair.of(state.getFirst(), transitions);
        }

        if (expression instanceof LabelExpression<EdgeType> labelExpression) {
            var label = labelExpression.getLabel();
            var position = lookupTable.getPositionLabelEdge(label);
            var transitions = new Vector<>(List.of(
                    Pair.of(stateCounter, new TransitionObject(stateCounter + 1, position, 1))));
            return Pair.of(stateCounter + 1, transitions);
        }

        if (expression instanceof AndExpression<EdgeType> andExpression) {
            var state1 = buildIntermediateRepresentation(stateCounter, andExpression.getExp1());
            var state2 = buildIntermediateRepresentation(state1.getFirst(), andExpression.getExp2());

            var transitions = new Vector<>(state1.getSecond());
            transitions.addAll(state2.getSecond());

            return Pair.of(state2.getFirst(), transitions);
        }

        if (expression instanceof XorExpression<EdgeType> xorExpression) {
            var state1 = buildIntermediateRepresentation(stateCounter + 1, xorExpression.getExp1());
            var state2 = buildIntermediateRepresentation(state1.getFirst() + 1, xorExpression.getExp2());

            var transitions = new Vector<>(state1.getSecond());
            transitions.addAll(state2.getSecond());
            transitions.addAll(List.of(
                    Pair.of(stateCounter, new TransitionObject(stateCounter + 1)),
                    Pair.of(stateCounter, new TransitionObject(state1.getFirst() + 1)),
                    Pair.of(state1.getFirst(), new TransitionObject(state2.getFirst() + 1)),
                    Pair.of(state2.getFirst(), new TransitionObject(state2.getFirst() + 1))));

            return Pair.of(state2.getFirst() + 1, transitions);
        }

        return Pair.of(stateCounter, new Vector<>());
    }

    @Override
    protected int[] constructBitVector(Edge graphObject) {
        var edgeLabels = graphObject.getLabels();
        var edgeProperties = graphObject.getProperties().entrySet();
        var leftNodeLabels = graphObject.getLeftNode().getLabels();
        var leftNodeProperties = graphObject.getLeftNode().getProperties().entrySet();
        var rightNodeLabels = graphObject.getRightNode().getLabels();
        var rightNodeProperties = graphObject.getRightNode().getProperties().entrySet();
        var vector = new int[lookupTable.getSize()];

        for (var label : edgeLabels) {
            vector[lookupTable.getPositionLabelEdge(label)] = 1;
        }
        for (var property : edgeProperties) {
            vector[lookupTable.getPositionPropertyEdge(property.getKey())] = lookupTable
                    .getPropertyEncoding(property.getValue());
        }

        for (var label : leftNodeLabels) {
            vector[lookupTable.getPositionLabelNode(label, true)] = 1;
        }
        for (var property : leftNodeProperties) {
            vector[lookupTable.getPositionPropertyNode(property.getKey(), true)] = lookupTable
                    .getPropertyEncoding(property.getValue());
        }

        for (var label : rightNodeLabels) {
            vector[lookupTable.getPositionLabelNode(label, false)] = 1;
        }
        for (var property : rightNodeProperties) {
            vector[lookupTable.getPositionPropertyNode(property.getKey(), false)] = lookupTable
                    .getPropertyEncoding(property.getValue());
        }

        return vector;
    }

    @Override
    protected boolean[] constructBitMask(boolean areLabelsOpen, boolean arePropertiesOpen,
            boolean areLeftNodeLabelsOpen, boolean areLeftNodePropertiesOpen,
            boolean areRightNodeLabelsOpen, boolean areRightNodePropertiesOpen) {
        return this.lookupTable.constructBitMask(areLabelsOpen, arePropertiesOpen,
                areLeftNodeLabelsOpen, areLeftNodePropertiesOpen, areRightNodeLabelsOpen,
                areRightNodePropertiesOpen);
    }
}
