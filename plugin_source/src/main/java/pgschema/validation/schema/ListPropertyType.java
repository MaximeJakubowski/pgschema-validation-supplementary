package pgschema.validation.schema;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.util.Objects;

@AllArgsConstructor
@Getter
@EqualsAndHashCode
public class ListPropertyType implements PropertyType {
    private PropertyType itemPropertyType;

    @Override
    public boolean fitsIn(PropertyType other) {
        if (Objects.isNull(other))
            return false;
        if (other instanceof ListPropertyType otherList) {
            return getItemPropertyType().equals(otherList.getItemPropertyType());
        }
        return other.toString().equalsIgnoreCase("string");
    }
}
