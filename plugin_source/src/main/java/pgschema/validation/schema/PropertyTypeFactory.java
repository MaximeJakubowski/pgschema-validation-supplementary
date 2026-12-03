package pgschema.validation.schema;

import java.awt.Point;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetTime;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.neo4j.values.storable.DurationValue;

public class PropertyTypeFactory {
    private static Map<Class<?>, Class<?>> primitivesMapping = new HashMap<>() {
        {
            put(double.class, Double.class);
            put(float.class, Float.class);
            put(int.class, Integer.class);
            put(long.class, Long.class);
            put(short.class, Short.class);
            put(boolean.class, Boolean.class);
        }
    };

    public static PropertyType of(Object value) {
        if (Objects.isNull(value)) {
            throw new IllegalArgumentException("Got a null value, cannot determine it's Neo4j property type");
        }
        var clazz = value.getClass();
        return of(clazz);
    }

    private static PropertyType of(Class<?> type) {
        if (type.isArray()) {
            return new ListPropertyType(of(type.getComponentType()));
        }

        if (type.isPrimitive()) {
            type = primitivesMapping.getOrDefault(type, type);
        }
        if (Number.class.isAssignableFrom(type)) {
            return Double.class.isAssignableFrom(type) || Float.class.isAssignableFrom(type)
                    ? SimplePropertyType.FLOAT
                    : SimplePropertyType.INT;
        }
        if (Boolean.class.isAssignableFrom(type)) {
            return SimplePropertyType.BOOLEAN;
        }
        if (String.class.isAssignableFrom(type)) {
            return SimplePropertyType.STRING;
        }
        if (Point.class.isAssignableFrom(type)) {
            return SimplePropertyType.POINT;
        }
        if (LocalDate.class.isAssignableFrom(type)) {
            return SimplePropertyType.DATE;
        }
        if (LocalTime.class.isAssignableFrom(type)) {
            return SimplePropertyType.LOCAL_TIME;
        }
        if (LocalDateTime.class.isAssignableFrom(type)) {
            return SimplePropertyType.LOCAL_DATETIME;
        }
        if (DurationValue.class.isAssignableFrom(type)) {
            return SimplePropertyType.DURATION;
        }
        if (OffsetTime.class.isAssignableFrom(type)) {
            return SimplePropertyType.ZONED_TIME;
        }
        if (ZonedDateTime.class.isAssignableFrom(type)) {
            return SimplePropertyType.ZONED_DATETIME;
        }
        throw new IllegalArgumentException("Got a class which doesn't fit neo4j schema! The class: %s %s"
                .formatted(type, type.isArray()));
    }
}
