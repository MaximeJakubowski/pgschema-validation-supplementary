package pgschema.validation.parser.listener;

import java.util.Set;

public interface DependencyItem {
    // Access the name (field: name)
    String getName();

    // Access the dependencies (field: partialExpression.getAllReferences())
    Set<String> getReferences();
}