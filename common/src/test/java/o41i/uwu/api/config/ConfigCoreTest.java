package o41i.uwu.api.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConfigCoreTest {
    @Test
    void configKeysSortByDepthThenLexically() {
        var shallowLaterLexically = ConfigKey.root("zeta");
        var shallowEarlierLexically = ConfigKey.root("alpha");
        var nestedEarlierLexically = ConfigKey.root("aardvark").makeChild("child");
        var nestedLaterLexically = ConfigKey.root("zeta").makeChild("child");

        assertTrue(shallowEarlierLexically.compareTo(shallowLaterLexically) < 0);
        assertTrue(shallowLaterLexically.compareTo(nestedEarlierLexically) < 0);
        assertTrue(nestedEarlierLexically.compareTo(nestedLaterLexically) < 0);
        assertNotEquals(0, shallowLaterLexically.compareTo(nestedLaterLexically));
    }

    @Test
    void numericRangeValidatesBoundsAndFormatsItsInterval() {
        var validator = iValidator.range(1, false, 10, true);

        assertEquals(2, validator.validate(2));
        assertEquals(10, validator.validate(10));
        assertThrows(IllegalArgumentException.class, () -> validator.validate(1));
        assertThrows(IllegalArgumentException.class, () -> validator.validate(11));
        assertEquals(" (1, 10]", validator.description().getString());
        assertThrows(IllegalArgumentException.class, () -> iValidator.range(5, 4));
        assertThrows(IllegalArgumentException.class, () -> iValidator.range(5, false, 5, true));
    }

    @Test
    void numericRangeRejectsNonFiniteBoundsAndValues() {
        assertThrows(IllegalArgumentException.class,
                () -> iValidator.range(Double.NaN, 1.0));
        var validator = iValidator.range(0.0, 1.0);
        assertThrows(IllegalArgumentException.class,
                () -> validator.validate(Double.POSITIVE_INFINITY));
    }
}
