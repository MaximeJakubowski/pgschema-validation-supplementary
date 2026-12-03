package pgschema.validation.matching;

import pgschema.validation.schema.Node;
import pgschema.validation.schema.NodeType;

/**
 * Type matching strategy that matches node types to a node.
 */
public interface NodeTypeMatchingStrategy extends TypeMatchingStrategy<NodeType, Node> {
}
