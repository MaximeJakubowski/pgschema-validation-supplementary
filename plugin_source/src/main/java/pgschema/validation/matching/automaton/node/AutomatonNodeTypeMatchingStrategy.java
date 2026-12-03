package pgschema.validation.matching.automaton.node;

import pgschema.validation.matching.NodeTypeMatchingStrategy;
import pgschema.validation.matching.automaton.Automaton;
import pgschema.validation.matching.automaton.LookupTable;
import pgschema.validation.matching.automaton.PropertyTypeEncodingBuilder;
import pgschema.validation.schema.ListPropertyType;
import pgschema.validation.schema.Node;
import pgschema.validation.schema.NodeType;
import pgschema.validation.schema.SimplePropertyType;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

public class AutomatonNodeTypeMatchingStrategy implements NodeTypeMatchingStrategy {
    @Override
    public Stream<NodeType> match(Node node, Collection<NodeType> toMatch) {
        var encodingBuilder = new PropertyTypeEncodingBuilder();
        encodingBuilder.register(SimplePropertyType.class);
        for (var propertyType : SimplePropertyType.class.getEnumConstants()) {
            encodingBuilder.register(new ListPropertyType(propertyType));
        }
        var encoding = encodingBuilder.build();

        var lookupTable = new LookupTable(toMatch, List.of(), encoding);

        var automatons = toMatch.stream().map(t -> new AutomatonNode(t, lookupTable)).toList();
        return automatons.stream()
                .filter(automaton -> automaton.matches(node))
                .map(Automaton::getGraphObjectType);
    }

    @Override
    public Function<Node, Stream<NodeType>> prepareMatcher(Collection<NodeType> toMatch) {
        var encodingBuilder = new PropertyTypeEncodingBuilder();
        encodingBuilder.register(SimplePropertyType.class);
        for (var propertyType : SimplePropertyType.class.getEnumConstants()) {
            encodingBuilder.register(new ListPropertyType(propertyType));
        }
        var encoding = encodingBuilder.build();

        var lookupTable = new LookupTable(toMatch, List.of(), encoding);

        var automatons = toMatch.stream().map(t -> new AutomatonNode(t, lookupTable)).toList();
        return node -> automatons.stream()
                .filter(automaton -> automaton.matches(node))
                .map(Automaton::getGraphObjectType);

    }
}
