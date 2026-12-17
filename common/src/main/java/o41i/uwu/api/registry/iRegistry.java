package o41i.uwu.api.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.UwuModCommon;
import o41i.uwu.registry.CommonRegistry;

import java.util.function.Supplier;

/**
 * Declare registries and entries during mod initialization.
 */
public interface iRegistry<T> {
    ResourceKey<Registry<T>> id();

    /**
     * Creates a live reference without registering an entry.
     */
    iRef<T> get(ResourceLocation id);
    default iRef<T> get(String id) {
        return this.get(UwuModCommon.rc(id));
    }

    /**
     * Fabric registers immediately. Forge and NeoForge invoke the supplier during RegisterEvent.
     */
    default iRef<T> register(ResourceLocation id, Supplier<T> createInstance) {
        UwuModCommon.LOG.debug("[{}] Register new item {}", this.id(), id);
        return this.get(id).register(createInstance);
    }
    default iRef<T> register(String id, Supplier<T> createInstance) {
        return this.register(UwuModCommon.rc(id), createInstance);
    }

    /**
     * Adds a custom registry to Minecraft's root registry.
     */
    static <T> iRegistry<T> create(ResourceLocation id) {
        ResourceKey<Registry<T>> key = ResourceKey.createRegistryKey(id);
        UwuModCommon.LOG.debug("Creating new registry {}", key);
        return new CommonRegistry<>(id, UwuModCommon.Platform.createRegistry(key));
    }

    static <T> iRegistry<T> createBuiltin(Registry<T> existing) {
        UwuModCommon.LOG.debug("Creating builtin registry {}", existing.key());
        return new CommonRegistry<>(existing);
    }
}
