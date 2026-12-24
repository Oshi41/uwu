package o41i.uwu.api.config;

import net.minecraft.network.chat.Component;
import o41i.uwu.UwuModCommon;

import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Supplier;

public abstract class ConfigField<T> implements iNamed, Supplier<T> {
    private final ConfigKey key;
    private final Component description;
    private final T defaultValue;
    private final List<iValidator<T>> _validators = new ArrayList<>();
    private LoadedValue<T> _value = LoadedValue.empty();
    private boolean dirty = false;

    public ConfigField(ConfigKey key, Component description, T defaultValue) {
        this.key = key;
        this.description = description;
        this.defaultValue = defaultValue;
    }

    protected abstract T parse(String string);

    protected String stringify(T value) {
        return value.toString();
    }

    protected T validate(T value) {
        for (var validator : this._validators) {
            value = validator.validate(value);
        }

        return value;
    }

    public ConfigField<T> validateWith(iValidator<T> validator) {
        this._validators.add(validator);
        return this;
    }

    @Override
    public ConfigKey key() {
        return key;
    }

    @Override
    public Component description() {
        var result = Component.literal("").append(this.description);
        this._validators.stream().map(iValidator::description).filter(Objects::nonNull).forEach(result::append);
        return result;
    }

    @Override
    public void load(Properties properties) {
        var key = this.key().getFullKey();
        if (!properties.containsKey(key)) {
            _value = LoadedValue.of(this.validate(this.defaultValue));
            dirty = true;
            return;
        }

        var parsedValue = this.parse(properties.getProperty(key));
        _value = LoadedValue.of(this.validate(parsedValue));
        dirty = false;
    }

    @Override
    public void save(Writer writer) {
        var header = this.key.indentation("  ");

        try {
            writer.write(header + "# " + this.description().getString() + System.lineSeparator());
            writer.write(header + this.key().getFullKey() + " = " + this.stringify(this.value()) + System.lineSeparator());
            this.dirty = false;
        } catch (Exception e) {
            UwuModCommon.LOG.error("Failed to save settings for {}", this.key().getFullKey(), e);
        }
    }

    @Override
    public boolean isDirty() {
        return this.dirty;
    }

    public T value() {
        return _value.orElse(defaultValue);
    }

    @Override
    public T get() {
        return this.value();
    }

    record LoadedValue<T>(T value, boolean wasLoaded) {
        static <T> LoadedValue<T> empty() {
            return new LoadedValue<>(null, false);
        }

        static <T> LoadedValue<T> of(T value) {
            return new LoadedValue<>(value, true);
        }

        public T orElse(T defaultValue) {
            return wasLoaded ? this.value : defaultValue;
        }
    }
}
