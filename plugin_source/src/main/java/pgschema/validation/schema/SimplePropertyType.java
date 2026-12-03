package pgschema.validation.schema;

public enum SimplePropertyType implements PropertyType {
    STRING,
    INT,
    LONG,
    FLOAT,
    DATE,
    DOUBLE,
    INT32,
    BOOLEAN,
    DURATION,
    LOCAL_DATETIME,
    LOCAL_TIME,
    POINT,
    ZONED_DATETIME,
    ZONED_TIME;

    /**
     * Checks if variable of type this fits into type @param other.
     *
     * @param other primitive type to check
     */
    public boolean fitsIn(PropertyType other) {
        if (this.equals(INT) && other.equals(LONG)) {
            return true;
        }
        if (this.equals(INT32) && (other.equals(INT) || other.equals(LONG))) {
            return true;
        }

        return this.equals(other);
    }

    public static SimplePropertyType fromString(String propertyType) {
        String p = propertyType.trim().toLowerCase();
        switch (p) {
            case "int" -> {
                return SimplePropertyType.INT;
            }
            case "string" -> {
                return SimplePropertyType.STRING;
            }
            case "long" -> {
                return SimplePropertyType.LONG;
            }
            case "int32" -> {
                return SimplePropertyType.INT32;
            }
            case "float" -> {
                return SimplePropertyType.FLOAT;
            }
            case "date" -> {
                return SimplePropertyType.DATE;
            }
            case "double" -> {
                return SimplePropertyType.DOUBLE;
            }
            case "bool", "boolean" -> {
                return SimplePropertyType.BOOLEAN;
            }
            case "duration" -> {
                return SimplePropertyType.DURATION;
            }
            case "localdatetime", "local_datetime", "local-date-time" -> {
                return SimplePropertyType.LOCAL_DATETIME;
            }
            case "localtime", "local_time", "local-time" -> {
                return SimplePropertyType.LOCAL_TIME;
            }
            case "point" -> {
                return SimplePropertyType.POINT;
            }
            case "zoneddatetime", "zoned_datetime", "zoned-date-time" -> {
                return SimplePropertyType.ZONED_DATETIME;
            }
            case "zonedtime", "zoned_time", "zoned-time" -> {
                return SimplePropertyType.ZONED_TIME;
            }
            default -> {
                throw new IllegalArgumentException("Unknown property type: %s".formatted(p));
            }
        }
    }
}
