package pgschema.validation.schema;

import java.util.Map;

public record LabelPropertySpec(Map<String, Property> properties,
                                boolean arePropertiesOpen,
                                boolean areLabelsOpen) {

    public LabelPropertySpec(Map<String, Property> properties) {
        this(properties,
                false,
                false);
    }
}
