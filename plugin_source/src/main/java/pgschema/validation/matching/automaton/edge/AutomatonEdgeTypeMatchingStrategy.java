package pgschema.validation.matching.automaton.edge;

import pgschema.validation.matching.EdgeTypeMatchingStrategy;
import pgschema.validation.matching.automaton.Automaton;
import pgschema.validation.matching.automaton.LookupTable;
import pgschema.validation.matching.automaton.PropertyTypeEncodingBuilder;
import pgschema.validation.schema.Edge;
import pgschema.validation.schema.EdgeType;
import pgschema.validation.schema.ListPropertyType;
import pgschema.validation.schema.SimplePropertyType;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

public class AutomatonEdgeTypeMatchingStrategy implements EdgeTypeMatchingStrategy {
    @Override
    public Stream<EdgeType> match(Edge edge, Collection<EdgeType> toMatch) {
        var encodingBuilder = new PropertyTypeEncodingBuilder();
        encodingBuilder.register(SimplePropertyType.class);
        for (var propertyType : SimplePropertyType.class.getEnumConstants()) {
            encodingBuilder.register(new ListPropertyType(propertyType));
        }
        var encoding = encodingBuilder.build();

        var lookupTable = new LookupTable(List.of(), toMatch, encoding);

        var automatons = toMatch.stream().map(t -> new AutomatonEdge(t, lookupTable)).toList();
        return automatons.stream()
                .filter(automaton -> automaton.matches(edge))
                .map(Automaton::getGraphObjectType);
    }

    @Override
    public Function<Edge, Stream<EdgeType>> prepareMatcher(Collection<EdgeType> toMatch) {
        var encodingBuilder = new PropertyTypeEncodingBuilder();
        encodingBuilder.register(SimplePropertyType.class);
        for (var propertyType : SimplePropertyType.class.getEnumConstants()) {
            encodingBuilder.register(new ListPropertyType(propertyType));
        }
        var encoding = encodingBuilder.build();

        var lookupTable = new LookupTable(List.of(), toMatch, encoding);

        var automatons = toMatch.stream().map(t -> new AutomatonEdge(t, lookupTable)).toList();

        return edge -> automatons.stream()
                .filter(automaton -> automaton.matches(edge))
                .map(Automaton::getGraphObjectType);

    }
}
