package o41i.uwu.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.registry.iRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class CommonRegistry<T> implements iRegistry<T> {
    private final ResourceKey<Registry<T>> _id;
    private final Supplier<Registry<T>> _innerRegistry;
    private final Map<ResourceLocation, iRef<T>> _entries = new HashMap<>();

    public CommonRegistry(ResourceLocation id, Supplier<Registry<T>> innerRegistry) {
        this._id = ResourceKey.createRegistryKey(id);
        this._innerRegistry = innerRegistry;
    }

    public CommonRegistry(Registry<T> builtIn) {
        this._id = ResourceKey.createRegistryKey(builtIn.key().location());
        this._innerRegistry = () -> builtIn;
    }

    @Override
    public ResourceKey<Registry<T>> id() {
        return _id;
    }

    @Override
    public iRef<T> get(ResourceLocation id) {
        if (!this._entries.containsKey(id)) {
            this._entries.put(id, new iRef<>() {
                private final ResourceKey<T> _key = ResourceKey.create(CommonRegistry.this._id, id);
                @Nullable
                private T _item;
                @Nullable
                private Supplier<T> _createInstanceCallback;

                @Override
                public ResourceKey<T> fullId() {
                    return _key;
                }

                /**
                 * Returns null while the entry is absent, even for registries with a default value.
                 */
                @Override
                public @Nullable T get() {
                    if (this._item == null) {
                        var reg = CommonRegistry.this._innerRegistry.get();
                        if (reg != null) {
                            var find = reg.getOptional(this._key);
                            find.ifPresent(t -> {
                                this._item = t;
                                UwuModCommon.LOG.debug("Registered {} to {}", this._key, CommonRegistry.this._id);
                            });
                        }
                    }

                    return this._item;
                }

                @Override
                public iRef<T> register(Supplier<T> createInstance) {
                    if (this._createInstanceCallback == null && this._item == null && createInstance != null) {
                        this._createInstanceCallback = createInstance;

                        UwuModCommon.Platform.register(CommonRegistry.this._id,
                                this.id(),
                                CommonRegistry.this._innerRegistry,
                                this._createInstanceCallback);
                    }

                    return this;
                }
            });
        }

        return _entries.get(id);
    }

    public int size() {
        return _entries.size();
    }
}
