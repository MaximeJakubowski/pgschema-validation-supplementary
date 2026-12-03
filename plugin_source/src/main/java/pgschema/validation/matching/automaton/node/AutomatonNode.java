package pgschema.validation.matching.automaton.node;

import org.jgrapht.alg.util.Pair;
import pgschema.validation.matching.automaton.Automaton;
import pgschema.validation.matching.automaton.LookupTable;
import pgschema.validation.matching.automaton.TransitionObject;
import pgschema.validation.schema.*;
import pgschema.validation.schema.expression.*;

import java.util.*;

public class AutomatonNode extends Automaton<NodeType, Node> {
    private final NodeType nodeType;

    public AutomatonNode(NodeType nodeType, LookupTable lookupTable) {
        super(new NodeTypeExpression(nodeType), lookupTable);
        this.nodeType = nodeType;
    }

    @Override
    public NodeType getGraphObjectType() {
        return this.nodeType;
    }

    @Override
    protected Pair<Integer, Vector<Pair<Integer, TransitionObject>>> buildIntermediateRepresentation(
            Integer stateCounter, Expression<NodeType> expression) {
        if (expression instanceof EmptyExpression) {
            return Pair.of(stateCounter, new Vector<>());
        }

        if (expression instanceof PointerExpression<NodeType> pointerExpression) {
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
                var position = lookupTable.getPositionPropertyNode(val.name());
                transitions.add(Pair.of(stateCounter,
                        new TransitionObject(stateCounter + 1, position, encoding, val.isOptional())));
                stateCounter += 1;
            }

            var state = buildIntermediateRepresentation(stateCounter,
                    pointerExpression.getPointee().expression());
            transitions.addAll(state.getSecond());

            return Pair.of(state.getFirst(), transitions);
        }

        if (expression instanceof LabelExpression<NodeType> labelExpression) {
            var label = labelExpression.getLabel();
            var position = lookupTable.getPositionLabelNode(label);
            var transitions = new Vector<>(List.of(
                    Pair.of(stateCounter, new TransitionObject(stateCounter + 1, position, 1))));
            return Pair.of(stateCounter + 1, transitions);
        }

        if (expression instanceof AndExpression<NodeType> andExpression) {
            var state1 = buildIntermediateRepresentation(stateCounter, andExpression.getExp1());
            var state2 = buildIntermediateRepresentation(state1.getFirst(), andExpression.getExp2());

            var transitions = new Vector<>(state1.getSecond());
            transitions.addAll(state2.getSecond());

            return Pair.of(state2.getFirst(), transitions);
        }

        if (expression instanceof XorExpression<NodeType> xorExpression) {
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

    protected boolean[] constructBitMask() {
        return lookupTable.constructBitMask(nodeType.labelPropertySpec().areLabelsOpen(),
                nodeType.labelPropertySpec().arePropertiesOpen());
    }

    @Override
    protected int[] constructBitVector(Node graphObject) {
        var labels = graphObject.getLabels();
        var properties = graphObject.getProperties().entrySet();

        var vector = new int[lookupTable.getSize()];
        for (var label : labels) {
            vector[lookupTable.getPositionLabelNode(label)] = 1;
        }
        for (var property : properties) {
            var position = lookupTable.getPositionPropertyNode(property.getKey());
            vector[position] = lookupTable.getPropertyEncoding(property.getValue());
        }
        return vector;
    }

    @Override
    protected boolean[] constructBitMask(boolean areLabelsOpen, boolean arePropertiesOpen,
            boolean areLeftNodeLabelsOpen, boolean areLeftNodePropertiesOpen,
            boolean areRightNodeLabelsOpen, boolean areRightNodePropertiesOpen) {
        return this.lookupTable.constructBitMask(areLabelsOpen, arePropertiesOpen);
    }
}
