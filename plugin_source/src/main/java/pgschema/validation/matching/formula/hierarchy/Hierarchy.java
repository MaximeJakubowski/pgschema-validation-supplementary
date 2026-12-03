package pgschema.validation.matching.formula.hierarchy;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Collection;
import java.util.Map;

// hierarchy is effectively a DAG
@Data
@AllArgsConstructor
public class Hierarchy<T> {
    private Map<T, ? extends Collection<T>> elem2Successors;
}
