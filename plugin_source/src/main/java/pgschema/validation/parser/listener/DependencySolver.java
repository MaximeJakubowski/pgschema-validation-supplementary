package pgschema.validation.parser.listener;

import java.util.*;

// topological sort
public class DependencySolver {
    public static <T extends DependencyItem> List<T> topologicalSort(Set<T> items) {
        // Index items by name
        Map<String, T> nameToItem = new HashMap<>();
        for (T item : items) {
            nameToItem.put(item.getName(), item);
        }

        List<T> sortedList = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Set<String> visiting = new HashSet<>();

        // Iterate and Visit
        for (T item : items) {
            if (!visited.contains(item.getName())) {
                visit(item, nameToItem, visited, visiting, sortedList);
            }
        }

        return sortedList;
    }

    private static <T extends DependencyItem> void visit(T current,
                                                  Map<String, T> nameToItem,
                                                  Set<String> visited,
                                                  Set<String> visiting,
                                                  List<T> sortedList) {

        String name = current.getName();

        // Cycle Detection
        if (visiting.contains(name)) {
            throw new IllegalStateException("Cycle detected involving: " + name);
        }

        if (visited.contains(name)) {
            return;
        }

        visiting.add(name);

        // Process References
        for (String refName : current.getReferences()) {
            T dependency = nameToItem.get(refName);
            // Only follow dependencies that are actually in the input set
            if (dependency != null) {
                visit(dependency, nameToItem, visited, visiting, sortedList);
            }
        }

        visiting.remove(name);
        visited.add(name);

        sortedList.add(current);
    }
}
