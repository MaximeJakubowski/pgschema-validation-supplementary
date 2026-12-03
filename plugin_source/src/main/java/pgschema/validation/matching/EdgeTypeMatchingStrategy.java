package pgschema.validation.matching;

import pgschema.validation.schema.Edge;
import pgschema.validation.schema.EdgeType;

/**
 * Type matching strategy that matches edge types to an edge.
 */
public interface EdgeTypeMatchingStrategy extends TypeMatchingStrategy<EdgeType, Edge> {
}
