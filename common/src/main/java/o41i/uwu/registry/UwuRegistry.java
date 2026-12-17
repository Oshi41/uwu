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
import java.util.Set;
import java.util.function.Supplier;

public class UwuRegistry<T> implements iRegistry<T> {
    private final Map<ResourceLocation, iRef<T>> entries = new HashMap<>();
    private final ResourceKey<? extends Registry<T>> key;
    private Registry<T> vanillaRegistry = null;
    private Supplier<Registry<T>> getVanillaRegistry = null;

    /**
     * Reuse built in registry
     * @param vanillaRegistry
     */
    public UwuRegistry(Registry<T> vanillaRegistry) {
        this.vanillaRegistry = vanillaRegistry;
        this.key = this.vanillaRegistry.key();
    }

    /**
     * Creating new registry from scratch
     * @param id
     */
    public UwuRegistry(ResourceLocation id) {
        this.key = ResourceKey.createRegistryKey(id);
        this.getVanillaRegistry = UwuModCommon.Platform.createRegistry(this.key);
    }

    /**
     * The underlying vanilla registry key.
     */
    @Override
    public ResourceKey<? extends Registry<T>> key() {
        return this.key;
    }

    /**
     * Convenience overload for a ResourceKey.
     *
     * @param key
     */
    @Override
    public iRef<T> ref(ResourceKey<T> key) {
        return this.entries.computeIfAbsent(key.location(), _1 -> new Ref(key));
    }

    /**
     * Registers (or returns existing) entry under the given id.
     *
     * @param id
     * @param createInstance
     */
    @Override
    public iRef<T> register(ResourceLocation id, Supplier<T> createInstance) {
        return this.ref(id).register(createInstance);
    }

    /**
     * Snapshot of all currently registered ids.
     */
    @Override
    public Set<ResourceLocation> ids() {
        return entries.keySet();
    }

    /**
     * The vanilla registry if it exists, otherwise null.
     */
    @Override
    public @Nullable Registry<T> vanilla() {
        if (this.vanillaRegistry == null && this.getVanillaRegistry != null) {
            this.vanillaRegistry = this.getVanillaRegistry.get();
        }

        return vanillaRegistry;
    }

    class Ref implements iRef<T> {
        private final ResourceKey<T> key;
        @Nullable
        private T value;
        @Nullable
        private Supplier<T> createInstance;

        Ref(ResourceKey<T> key) {
            this.key = key;
        }

        @Override
        public ResourceKey<T> fullId() {
            return this.key;
        }

        /**
         * Returns null while the entry is absent, even for registries with a default value.
         */
        @Override
        public @Nullable T get() {
            if (this.value == null) {
                var reg = UwuRegistry.this.vanilla();
                if (reg != null) {
                    var found = reg.get(this.key);
                    if (found != null) {
                        this.value = found;
                        UwuModCommon.LOG.debug("Found entry for key {}", this.key);
                    }
                }
            }

            return this.value;
        }

        /**
         * Registers the entry if not already present.
         *
         * @param createInstance
         * @return this reference, for chaining
         */
        @Override
        public iRef<T> register(Supplier<T> createInstance) {
            if (this.value == null && this.createInstance == null && createInstance != null) {
                this.createInstance = UwuModCommon.Platform.register(UwuRegistry.this::vanilla, this.id(), createInstance);
            }

            return this;
        }
    }
}
