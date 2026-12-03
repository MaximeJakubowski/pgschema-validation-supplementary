package pgschema.validation.matching.formula.hierarchy;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Iterates over the hierarchy in the parent manner.
 * The iteration invariant is that all the ancestors of the current type
 * must have been returned by the iterator earlier.
 * Therefore, all the successors of the node
 * will be returned after it.
 *
 * @param <T> - type of elements the hierarchy stores.
 */
public class HierarchyIterator<T> implements Iterator<T> {
    private final Hierarchy<T> hierarchy;
    private final Hierarchy<T> oldHierarchy;

    public HierarchyIterator(Hierarchy<T> hierarchy) {
        this.hierarchy = reverseHierarchy(hierarchy);
        this.oldHierarchy = hierarchy;
    }

    private Hierarchy<T> reverseHierarchy(Hierarchy<T> hierarchy) {
        var elem2Successors = hierarchy.getElem2Successors();
        var allElems = new HashSet<>(elem2Successors.keySet());
        allElems.addAll(elem2Successors.values().stream().flatMap(Collection::stream).collect(Collectors.toSet()));
        var elem2Ancestors = new HashMap<T, Set<T>>();
        for (var elem : allElems) {
            elem2Ancestors.put(elem, new HashSet<>());
        }

        for (var entry : elem2Successors.entrySet()) {
            var ancestor = entry.getKey();
            for (var elem : entry.getValue()) {
                elem2Ancestors.get(elem).add(ancestor);
            }
        }

        return new Hierarchy<>(elem2Ancestors);
    }

    private Optional<T> findElemWithoutAncestors() {
        return hierarchy.getElem2Successors().entrySet().stream().filter(
                (entry) -> entry.getValue().isEmpty()
        ).map(Map.Entry::getKey).findAny();
    }

    @Override
    public boolean hasNext() {
        return findElemWithoutAncestors().isPresent();
    }

    private void removeElemFromHierarchy(T elem) {
        hierarchy.getElem2Successors().remove(elem);
        var elemSuccessors = this.oldHierarchy.getElem2Successors().get(elem);
        if (Objects.isNull(elemSuccessors)) {
            return;
        }
        for (var elemSuccessor : elemSuccessors) {
            hierarchy.getElem2Successors().get(elemSuccessor).remove(elem);
        }
    }

    @Override
    public T next() {
        var maybeElemWithoutAncestors = findElemWithoutAncestors();
        if (maybeElemWithoutAncestors.isEmpty()) {
            throw new NoSuchElementException("The hierarchy iterator has exhausted the hierarchy");
        }
        var elem = maybeElemWithoutAncestors.get();
        removeElemFromHierarchy(elem);
        return elem;
    }
}
