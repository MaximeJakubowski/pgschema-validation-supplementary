package pgschema.validation.matching.automaton;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Vector;

import pgschema.validation.matching.automaton.visitors.EdgeCollectLabelsVisitor;
import pgschema.validation.matching.automaton.visitors.EdgeCollectNodesLabelsVisitor;
import pgschema.validation.matching.automaton.visitors.EdgeCollectNodesPropertiesVisitor;
import pgschema.validation.matching.automaton.visitors.EdgeCollectPropertiesVisitor;
import pgschema.validation.matching.automaton.visitors.NodeCollectLabelsVisitor;
import pgschema.validation.matching.automaton.visitors.NodeCollectPropertiesVisitor;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.PropertyType;
import pgschema.validation.schema.expression.EdgeTypeExpression;
import pgschema.validation.schema.expression.NodeTypeExpression;

public class LookupTable {
    private final Map<String, Integer> nodePositions = new HashMap<>();
    private final Map<String, Integer> edgePositions = new HashMap<>();
    private final Map<? extends PropertyType, Integer> encoding;
    private final int size;
    private final Vector<Boolean> labelsBitMask = new Vector<>();

    private static final int EPSILON_POSITION = 0;
    private static final int NOT_EXISTING_LABEL_POSITION = 1;
    private static final int NOT_EXISTING_PROPERTY_POSITION = 2;
    private static final int NOT_EXISTING_LEFT_NODE_LABEL_POSITION = 3;
    private static final int NOT_EXISTING_LEFT_NODE_PROPERTY_POSITION = 4;
    private static final int NOT_EXISTING_RIGHT_NODE_LABEL_POSITION = 5;
    private static final int NOT_EXISTING_RIGHT_NODE_PROPERTY_POSITION = 6;
    private static final int NUM_OF_SPECIAL_POSITIONS = 7;

    public LookupTable(Collection<NodeType> nodeTypes, Collection<EdgeType> edgeTypes,
            Map<? extends PropertyType, Integer> encoding) {
        this.encoding = encoding;

        int counter = NUM_OF_SPECIAL_POSITIONS;

        // Data layout for the user:
        // [notExisting label bit, notExisting property bit, edgesBits, nodeBits x 3]

        for (EdgeType edgeType : edgeTypes) {
            var edgeTypePointer = new EdgeTypeExpression(edgeType);
            var edgeLabels = edgeTypePointer.visit(new EdgeCollectLabelsVisitor());
            var edgeProperties = edgeTypePointer.visit(new EdgeCollectPropertiesVisitor());

            for (var label : edgeLabels) {
                if (!this.edgePositions.containsKey("L" + label)) {
                    this.edgePositions.put("L" + label, counter++);
                    this.labelsBitMask.add(true);
                }
            }
            for (var property : edgeProperties) {
                if (!this.edgePositions.containsKey("P" + property.name())) {
                    this.edgePositions.put("P" + property.name(), counter++);
                    this.labelsBitMask.add(false);
                }
            }
        }

        for (EdgeType edgeType : edgeTypes) {
            var edgeTypePointer = new EdgeTypeExpression(edgeType);
            var nodeLabels = edgeTypePointer.visit(new EdgeCollectNodesLabelsVisitor());
            var nodeProperties = edgeTypePointer.visit(new EdgeCollectNodesPropertiesVisitor());

            for (var label : nodeLabels) {
                if (!this.nodePositions.containsKey("L" + label)) {
                    this.nodePositions.put("L" + label, counter++);
                    this.labelsBitMask.add(true);
                }
            }
            for (var property : nodeProperties) {
                if (!this.nodePositions.containsKey("P" + property.name())) {
                    this.nodePositions.put("P" + property.name(), counter++);
                    this.labelsBitMask.add(false);
                }
            }
        }

        for (NodeType nodeType : nodeTypes) {
            var nodeTypePointer = new NodeTypeExpression(nodeType);
            var nodeLabels = nodeTypePointer.visit(new NodeCollectLabelsVisitor());
            var nodeProperties = nodeTypePointer.visit(new NodeCollectPropertiesVisitor());

            for (var label : nodeLabels) {
                if (!this.nodePositions.containsKey("L" + label)) {
                    this.nodePositions.put("L" + label, counter++);
                    this.labelsBitMask.add(true);
                }
            }
            for (var property : nodeProperties) {
                if (!this.nodePositions.containsKey("P" + property.name())) {
                    this.nodePositions.put("P" + property.name(), counter++);
                    this.labelsBitMask.add(false);
                }
            }
        }

        counter += 2 * this.nodePositions.size();

        this.size = counter;
    }

    public int getPositionLabelNode(String label) {
        return nodePositions.getOrDefault("L" + label, NOT_EXISTING_LABEL_POSITION);
    }

    public int getPositionLabelNode(String label, Boolean isLeft) {
        Integer position = nodePositions.get("L" + label);
        if (position == null)
            return isLeft ? NOT_EXISTING_LEFT_NODE_LABEL_POSITION : NOT_EXISTING_RIGHT_NODE_LABEL_POSITION;
        return isLeft ? position + nodePositions.size() : position + 2 * nodePositions.size();
    }

    public int getPositionPropertyNode(String name) {
        return nodePositions.getOrDefault("P" + name, NOT_EXISTING_PROPERTY_POSITION);
    }

    public int getPositionPropertyNode(String name, Boolean isLeft) {
        Integer position = nodePositions.get("P" + name);
        if (position == null)
            return isLeft ? NOT_EXISTING_LEFT_NODE_PROPERTY_POSITION : NOT_EXISTING_RIGHT_NODE_PROPERTY_POSITION;
        return isLeft ? position + nodePositions.size() : position + 2 * nodePositions.size();

    }

    public int getPositionLabelEdge(String label) {
        return edgePositions.getOrDefault("L" + label, NOT_EXISTING_LABEL_POSITION);
    }

    public int getPositionPropertyEdge(String name) {
        return edgePositions.getOrDefault("P" + name, NOT_EXISTING_PROPERTY_POSITION);
    }

    public int getPropertyEncoding(PropertyType type) {
        return encoding.get(type);
    }

    public int getSize() {
        return this.size;
    }

    public boolean[] constructBitMask(boolean areLabelsOpen, boolean arePropertiesOpen) {
        var mask = new boolean[this.size];

        mask[EPSILON_POSITION] = true;
        mask[NOT_EXISTING_LABEL_POSITION] = areLabelsOpen;
        mask[NOT_EXISTING_PROPERTY_POSITION] = arePropertiesOpen;

        for (int i = 0; i < this.labelsBitMask.size(); i++) {
            mask[i + NUM_OF_SPECIAL_POSITIONS] = this.labelsBitMask.get(i) && areLabelsOpen;
            mask[i + NUM_OF_SPECIAL_POSITIONS] |= !this.labelsBitMask.get(i) && arePropertiesOpen;
        }

        return mask;
    }

    public boolean[] constructBitMask(boolean areLabelsOpen, boolean arePropertiesOpen, boolean areLeftNodeLabelsOpen,
            boolean areLeftNodePropertiesOpen, boolean areRightNodeLabelsOpen, boolean areRightNodePropertiesOpen) {
        var mask = new boolean[this.size];
        var nodesSize = this.nodePositions.size();

        mask[EPSILON_POSITION] = true;
        mask[NOT_EXISTING_LABEL_POSITION] = areLabelsOpen;
        mask[NOT_EXISTING_PROPERTY_POSITION] = arePropertiesOpen;
        mask[NOT_EXISTING_LEFT_NODE_LABEL_POSITION] = areLeftNodeLabelsOpen;
        mask[NOT_EXISTING_LEFT_NODE_PROPERTY_POSITION] = areLeftNodePropertiesOpen;
        mask[NOT_EXISTING_RIGHT_NODE_LABEL_POSITION] = areRightNodeLabelsOpen;
        mask[NOT_EXISTING_RIGHT_NODE_PROPERTY_POSITION] = areRightNodePropertiesOpen;

        int i = 0;
        for (; i < this.labelsBitMask.size(); i++) {
            mask[i + NUM_OF_SPECIAL_POSITIONS] = this.labelsBitMask.get(i) && areLabelsOpen;
            mask[i + NUM_OF_SPECIAL_POSITIONS] |= !this.labelsBitMask.get(i) && arePropertiesOpen;
        }
        for (; i < this.labelsBitMask.size() + nodesSize; i++) {
            mask[i + NUM_OF_SPECIAL_POSITIONS] = this.labelsBitMask.get(i - nodesSize) && areLeftNodeLabelsOpen;
            mask[i + NUM_OF_SPECIAL_POSITIONS] |= !this.labelsBitMask.get(i - nodesSize) && areLeftNodePropertiesOpen;
        }
        for (; i < this.labelsBitMask.size() + 2 * nodesSize; i++) {
            mask[i + NUM_OF_SPECIAL_POSITIONS] = this.labelsBitMask.get(i - 2 * nodesSize) && areRightNodeLabelsOpen;
            mask[i + NUM_OF_SPECIAL_POSITIONS] |= !this.labelsBitMask.get(i - 2 * nodesSize)
                    && areRightNodePropertiesOpen;
        }

        return mask;
    }
}
