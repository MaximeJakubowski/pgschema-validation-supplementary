package pgschema.validation.matching.formula.hierarchy;

import java.util.Collection;

public interface HierarchyCreator<T> {
    Hierarchy<T> createHierarchy(Collection<T> elems);
}
