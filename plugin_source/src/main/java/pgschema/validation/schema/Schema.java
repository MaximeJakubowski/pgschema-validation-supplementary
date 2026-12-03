package pgschema.validation.schema;

import java.util.Set;

public record Schema(Set<NodeType> nodeTypes,
                     Set<EdgeType> edgeTypes) {
}
