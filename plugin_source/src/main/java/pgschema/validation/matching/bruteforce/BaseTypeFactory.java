package pgschema.validation.matching.bruteforce;

import pgschema.validation.schema.Property;

import java.util.*;

/**
 * Factory for creating BaseTypes in the context of a schema / node.
 * It needs to be given all labels and properties in constructor
 * that it might encounter during base type creation later.
 */
public class BaseTypeFactory {
    private Map<String, Integer> label2Bit;
    private Map<String, Integer> property2Bit;

    public BaseTypeFactory(Set<String> allLabels,
                           Set<String> allProperties) {
        label2Bit = new HashMap<>(allLabels.size());
        property2Bit = new HashMap<>(allProperties.size());

        var it = allLabels.iterator();
        for (int i = 0; it.hasNext(); ++i) {
            label2Bit.put(it.next(), i);
        }

        it = allProperties.iterator();
        for (int i = allLabels.size(); it.hasNext(); ++i) {
            property2Bit.put(it.next(), i);
        }
    }

    public BaseType createSimpleType(Collection<String> labels,
                                     Collection<Property> properties) {
        boolean[] labelsProperties = new boolean[label2Bit.size() + property2Bit.size()];
        for (var label : labels) {
            labelsProperties[label2Bit.get(label)] = true;
        }
        for (var property : properties) {
            labelsProperties[property2Bit.get(property.name())] = true;
        }

        return new BaseType(labelsProperties);
    }

    public BaseType createSimpleType(Collection<String> labels,
                                     Collection<Property> properties,
                                     boolean areLabelsOpen,
                                     boolean arePropertiesOpen) {
        boolean[] labelsProperties = new boolean[label2Bit.size() + property2Bit.size()];

        if (areLabelsOpen) {
            Arrays.fill(labelsProperties, 0, this.label2Bit.size(), true);
        } else {
            for (var label : labels) {
                labelsProperties[label2Bit.get(label)] = true;
            }
        }

        if (arePropertiesOpen) {
            Arrays.fill(labelsProperties, this.label2Bit.size(), this.property2Bit.size() + this.label2Bit.size(), true);

        } else {
            for (var property : properties) {
                if (property2Bit.containsKey(property.name())) {
                    labelsProperties[property2Bit.get(property.name())] = true;
                }
            }
        }

        return new BaseType(labelsProperties);
    }

    public BaseType createEmptyBaseType() {
        // TODO: we should abstract this away to avoid creating this type multiple times
        // we should instead use Singleton here
        boolean[] labelsProperties = new boolean[label2Bit.size() + property2Bit.size()];
        return new BaseType(labelsProperties);
    }
}
