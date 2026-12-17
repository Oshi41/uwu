package o41i.uwu.api.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.UwuModCommon;

import java.util.function.Supplier;

/** Declare registries and entries during mod initialization. */
public interface iRegistry<T> {
    ResourceKey<Registry<T>> id();

    /** Creates a live reference without registering an entry. */
    iRef<T> get(ResourceLocation id);

    /** Fabric registers immediately. Forge and NeoForge invoke the supplier during RegisterEvent. */
    iRef<T> register(ResourceLocation id, Supplier<T> createInstance);

    /** Adds a custom registry to Minecraft's root registry. */
    static <T> iRegistry<T> create(ResourceLocation id) {
        ResourceKey<Registry<T>> key = ResourceKey.createRegistryKey(id);
        UwuModCommon.LOG.debug("Creating new registry {}", key);
        return new RegistryView<>(key, UwuModCommon.Platform.createRegistry(key));
    }

    static <T> iRegistry<T> createBuiltin(Registry<T> existing) {
        UwuModCommon.LOG.debug("Creating builtin registry {}", existing.key());
        return new RegistryView<>(ResourceKey.createRegistryKey(existing.key().location()), () -> existing);
    }
}
