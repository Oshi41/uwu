package o41i.uwu.platform;

import com.mojang.datafixers.kinds.Const;
import com.mojang.serialization.Lifecycle;
import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.impl.registry.sync.FabricRegistryInit;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import o41i.uwu.Constants;
import o41i.uwu.services.DataRef;
import o41i.uwu.services.IPlatformHelper;
import net.fabricmc.loader.api.FabricLoader;

import java.util.function.Supplier;

public class FabricPlatformHelper implements IPlatformHelper {

    @Override
    public String loaderName() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public boolean isDev() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    /**
     * Creating bnrand new registry and push it to BuiltinRegistries.REGISTRIES
     *
     * @param name
     * @return
     */
    @Override
    public <T> ResourceKey<? extends Registry<T>> createRegistry(String name) {
        ResourceKey<Registry<T>> key = ResourceKey.createRegistryKey(Constants.rc(name));
        var registry = FabricRegistryBuilder.createSimple(key).buildAndRegister();
        return registry.key();
    }

    /**
     * Carefuylly register single object
     *
     * @param key
     * @param createInstance
     */
    @Override
    public <T> DataRef<T> register(ResourceKey<T> key, Supplier<T> createInstance) {
        var reg = BuiltInRegistries.REGISTRY.getHolder(key.registry());
        if (reg == null) {
            Constants.LOG.error("Registry {} not found", key.registry());
        } else {

        }

        return null;
    }
}
