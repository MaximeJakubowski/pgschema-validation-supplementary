package pgschema.validation.matching.bruteforce;

import lombok.Data;

import java.util.Arrays;
import java.util.function.BinaryOperator;


@Data
public class BaseType {
    private final boolean[] labelsProperties;

    public BaseType applyBitwise(BinaryOperator<Boolean> operator,
                                 BaseType other) {

        if (other.labelsProperties.length != this.labelsProperties.length) {
            throw new RuntimeException("Bitwise operation on two SimpleTypes with different lengths is illegal;");
        }

        var bits = Arrays.copyOf(this.labelsProperties, this.labelsProperties.length);

        for (int i = 0; i < other.labelsProperties.length; ++i) {
            bits[i] = operator.apply(other.labelsProperties[i], bits[i]);
        }

        return new BaseType(bits);
    }

    public BaseType or(BaseType other) {
        return this.applyBitwise(
                (x, y) -> x || y,
                other
        );
    }

    public boolean containsAllLabelsAndProperties() {
        for (boolean labelsProperty : labelsProperties) {
            if (!labelsProperty) {
                return false;
            }
        }
        return true;
    }
}
