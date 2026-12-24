package o41i.uwu.api.config;

import net.minecraft.network.chat.Component;

import java.math.BigDecimal;
import java.util.Objects;

public interface iValidator<T> {
    T validate(T value);

    Component description();

    static <T extends Number> iValidator<T> range(T min, T max) {
        return iValidator.range(min, true, max, true);
    }
    static <T extends Number> iValidator<T> range(T min, boolean minInclusive, T max, boolean maxInclusive) {
        Objects.requireNonNull(min, "Minimum cannot be null");
        Objects.requireNonNull(max, "Maximum cannot be null");
        BigDecimal lower = decimal(min);
        BigDecimal upper = decimal(max);
        int boundsComparison = lower.compareTo(upper);
        if (boundsComparison > 0
                || (boundsComparison == 0 && (!minInclusive || !maxInclusive))) {
            throw new IllegalArgumentException("Numeric range is empty");
        }

        return new iValidator<T>() {
            @Override
            public T validate(T value) {
                Objects.requireNonNull(value, "Validated value cannot be null");
                BigDecimal numericValue = decimal(value);
                int lowerComparison = numericValue.compareTo(lower);
                int upperComparison = numericValue.compareTo(upper);
                if (lowerComparison < 0 || (lowerComparison == 0 && !minInclusive)
                        || upperComparison > 0 || (upperComparison == 0 && !maxInclusive)) {
                    throw new IllegalArgumentException(
                            "Value " + value + " is outside the configured numeric range");
                }
                return value;
            }

            @Override
            public Component description() {
                String left = minInclusive ? "[" : "(";
                String right = maxInclusive ? "]" : ")";
                return Component.literal(" " + left + min + ", " + max + right);
            }
        };
    }

    private static BigDecimal decimal(Number number) {
        try {
            return new BigDecimal(number.toString());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Numeric range values must be finite: " + number, exception);
        }
    }
}
