package pgschema.validation.schema;

public record Property(String name,
                       PropertyType type,
                       boolean isOptional) {
    public Property(String name,
                    PropertyType type) {
        this(name, type, false);
    }
}
