package o41i.uwu.platform;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.UwuModCommon;
import o41i.uwu.services.iPlatform;

import java.util.function.Supplier;

public class FabricPlatformHelper implements iPlatform {

    @Override
    public String platform() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public <T> Supplier<T> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<T> createInstance) {
        return (Supplier<T>) Registry.registerForHolder(registry.get(), id, createInstance.get());
    }

    @Override
    public <T> Supplier<Registry<T>> createRegistry(ResourceKey<? extends Registry<T>> key) {
        var registry = FabricRegistryBuilder.createSimple((ResourceKey<Registry<T>>) key).buildAndRegister();
        UwuModCommon.LOG.info("Registered registry {}", key);
        return () -> registry;

    }
}
