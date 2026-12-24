package o41i.uwu.api.config;

import net.minecraft.network.chat.Component;
import o41i.uwu.UwuModCommon;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;

public abstract class ConfigContainer implements iSaved {
    private final Map<ConfigKey, iNamed> content = new HashMap<>();

    protected abstract ConfigKey createChild(String key);

    //#region Add sections
    public ConfigSection section(String key) {
        return section(key, Component.empty());
    }

    public ConfigSection section(String key, Component description) {
        return (ConfigSection) this.content.computeIfAbsent(this.createChild(key), k -> {
            UwuModCommon.LOG.info("Creating config section for key: {}", k);
            return new ConfigSection(description, k);
        });
    }

    //#endregion

    //#region Add Fields

    public ConfigField<Boolean> field(String key, Boolean defaultValue, Component description) {
        return (ConfigField<Boolean>) this.content.computeIfAbsent(this.createChild(key), k -> {
            UwuModCommon.LOG.info("Creating bool field {}", k.getFullKey());
            return new ConfigField<>(k, description, defaultValue) {
                @Override
                protected Boolean parse(String string) {
                    return Boolean.valueOf(string);
                }
            };
        });
    }

    public ConfigField<Long> field(String key, long defaultValue, Component description) {
        return (ConfigField<Long>) this.content.computeIfAbsent(this.createChild(key), k -> {
            UwuModCommon.LOG.info("Creating long field {}", k.getFullKey());
            return new ConfigField<>(k, description, defaultValue) {
                @Override
                protected Long parse(String string) {
                    return Long.valueOf(string);
                }
            };
        });
    }

    @SuppressWarnings("unchecked")
    private static <T extends Number> T parseNumber(T defaultValue, String value) {
        String text = value.trim();
        if (defaultValue instanceof Byte) return (T) Byte.valueOf(text);
        if (defaultValue instanceof Short) return (T) Short.valueOf(text);
        if (defaultValue instanceof Integer) return (T) Integer.valueOf(text);
        if (defaultValue instanceof Long) return (T) Long.valueOf(text);
        if (defaultValue instanceof Float) return (T) Float.valueOf(text);
        if (defaultValue instanceof Double) return (T) Double.valueOf(text);
        if (defaultValue instanceof BigInteger) return (T) new BigInteger(text);
        if (defaultValue instanceof BigDecimal) return (T) new BigDecimal(text);
        throw new IllegalArgumentException(
                "Unsupported numeric config type: " + defaultValue.getClass().getName());
    }

    //#endregion

    protected void forEach(Consumer<iNamed> fn) {
        var containers = this.content.values().stream().filter(x -> x instanceof ConfigContainer)
                .sorted(Comparator.comparing(iNamed::key))
                .toList();

        var others = this.content.values().stream()
                .filter(x -> !containers.contains(x))
                .sorted(Comparator.comparing(iNamed::key))
                .toList();

        containers.forEach(fn);
        others.forEach(fn);
    }

    //#region iSaved

    @Override
    public void load(Properties properties) {
        forEach(x -> x.load(properties));
    }

    @Override
    public void save(Writer writer) {
        forEach(x -> x.save(writer));
    }

    @Override
    public boolean isDirty() {
        return content.values().stream().anyMatch(iNamed::isDirty);
    }

    //#endregion

    public class ConfigSection extends ConfigContainer implements iNamed {
        private final Component description;
        private final ConfigKey key;

        public ConfigSection(Component description, ConfigKey key) {
            this.description = description;
            this.key = key;
        }

        @Override
        protected ConfigKey createChild(String key) {
            return this.key().makeChild(key);
        }

        @Override
        public ConfigKey key() {
            return key;
        }

        @Override
        public Component description() {
            return this.description;
        }

        @Override
        public void save(Writer writer) {
            var header = this.key.indentation("  ");

            try {
                writer.write(header + "#" + System.lineSeparator());
                writer.write(header + "# " + this.description().getString() + System.lineSeparator());
                writer.write(header + "#" + System.lineSeparator());

            } catch (IOException e) {
                UwuModCommon.LOG.error("Failed to save settings for {}", this.key().getFullKey(), e);
            }


            super.save(writer);

            try {
                writer.write(System.lineSeparator());
                writer.write(System.lineSeparator());
            } catch (IOException e) {
                UwuModCommon.LOG.error("Failed to save settings for {}", this.key().getFullKey(), e);
            }
        }
    }
}
