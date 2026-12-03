package pgschema.validation.matching.automaton;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import pgschema.validation.schema.PropertyType;

public final class PropertyTypeEncodingBuilder {
    private final Set<PropertyType> universe = new HashSet<>();

    public PropertyTypeEncodingBuilder register(Class<? extends Enum<? extends PropertyType>> enumClass) {
        Enum<? extends PropertyType>[] constants = enumClass.getEnumConstants();
        for (var e : constants) {
            this.universe.add((PropertyType) e);
        }
        return this;
    }

    public PropertyTypeEncodingBuilder register(PropertyType type) {
        this.universe.add(type);
        return this;
    }

    public Map<PropertyType, Integer> build() {
        Map<PropertyType, Integer> baseBits = new HashMap<>();
        Map<PropertyType, Integer> finalEncoding = new HashMap<>();

        List<PropertyType> allTypes = new ArrayList<>(universe);

        if (allTypes.size() > 32) {
            throw new IllegalStateException("Too many property types! Max is 32, but got " + allTypes.size());
        }

        for (int i = 0; i < allTypes.size(); i++) {
            baseBits.put(allTypes.get(i), 1 << i);
        }

        for (var a : allTypes) {
            int mask = baseBits.get(a);
            for (PropertyType b : allTypes) {
                if (a.fitsIn(b)) {
                    mask |= baseBits.get(b);
                }
            }
            finalEncoding.put(a, mask);
        }

        return Map.copyOf(finalEncoding);
    }
}
