package o41i.uwu.services;

import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.Constants;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.locks.Condition;
import java.util.function.Supplier;

public class DataRef<T> implements Supplier<T> {
    public final ResourceKey<T> key;
    private T _value = null;
    private Registry<T> _registry = null;

    public DataRef(ResourceKey<T> key) {
        this.key = key;
    }

    protected Registry<T> registry() {
        if (this._registry != null)
            return this._registry;

        var registry = BuiltInRegistries.REGISTRY.get(this.key.registry());
        if (registry == null) {
            Constants.LOG.warn("No registry was found for: {}", this.key.registry());
            return null;
        }

        this._registry = (Registry<T>) registry;

        Constants.LOG.debug("Registry {} installed: for {} item", this._registry.key(), this.key);

        return this._registry;
    }

    protected T value() {
        if (this._value != null)
            return this._value;

        var reg = this.registry();
        if (reg == null)
            return null;

        if (this.key == null) {
            Constants.LOG.warn("DataRef object has no key provided");
            return null;
        }

        var item = reg.getHolder(this.key);
        if (item.isEmpty()) {
            Constants.LOG.warn("No item was found for: {}", this.key);
            return null;
        }

        if (!item.get().isBound()) {
            Constants.LOG.warn("No item was found for: {}", this.key);
            return null;
        }

        var val = item.get().value();
        if (val != null) {
            Constants.LOG.debug("Data Ref {} was changed", this.key);
            this._value = val;
        }

        return this._value;
    }

    /**
     * Gets a result.
     *
     * @return a result
     */
    @Override
    public T get() {
        return null;
    }

    public void refresh() {
        this._value = null;
        this._registry = null;

        Constants.LOG.debug("Data Ref {} force refreshed", this.value());
    }
}
