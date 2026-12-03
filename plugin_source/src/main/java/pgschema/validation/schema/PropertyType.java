package pgschema.validation.schema;

public interface PropertyType {
    /**
     * Checks if variable of type this fits into type @param other.
     *
     * @param other property type to check
     */
    boolean fitsIn(PropertyType other);
}
