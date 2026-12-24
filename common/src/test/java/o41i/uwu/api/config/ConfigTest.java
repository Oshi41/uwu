package o41i.uwu.api.config;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {
    @Test
    void loadsAndSavesValidatedLongValues() {
        var amount = longField("common", "amount", "Amount", 10L)
                .validateWith(iValidator.range(1L, 20L));
        var values = properties("common.amount", "15");

        amount.load(values);

        assertEquals(15L, amount.value());
        assertFalse(amount.isDirty());

        var writer = new StringWriter();
        amount.save(writer);
        assertTrue(writer.toString().contains("# Amount [1, 20]"));
        assertTrue(writer.toString().contains("common.amount = 15"));
        assertFalse(amount.isDirty());
    }

    @Test
    void missingValueUsesDefaultAndMarksFieldDirty() {
        var amount = longField("common", "amount", "Amount", 10L);

        amount.load(new Properties());

        assertEquals(10L, amount.value());
        assertTrue(amount.isDirty());
    }

    @Test
    void rejectsMalformedAndOutOfRangeValues() {
        var amount = longField("common", "amount", "Amount", 10L)
                .validateWith(iValidator.range(1L, 20L));

        assertThrows(NumberFormatException.class,
                () -> amount.load(properties("common.amount", "not-a-number")));
        assertThrows(IllegalArgumentException.class,
                () -> amount.load(properties("common.amount", "21")));
    }

    private static ConfigField<Long> longField(String section, String key, String description, long defaultValue) {
        var fullKey = ConfigKey.root(section).makeChild(key);
        return new ConfigField<>(fullKey, Component.literal(description), defaultValue) {
            @Override
            protected Long parse(String value) {
                return Long.valueOf(value);
            }
        };
    }

    private static Properties properties(String key, String value) {
        var properties = new Properties();
        properties.setProperty(key, value);
        return properties;
    }
}
