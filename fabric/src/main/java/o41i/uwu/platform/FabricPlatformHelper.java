package o41i.uwu.platform;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.services.IPlatformHelper;

import java.util.function.Supplier;

public class FabricPlatformHelper implements IPlatformHelper {
    @Override
    public CreativeModeTab.Builder creativeTabBuilder() {
        return net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup.builder();
    }

    @Override
    public <T> Supplier<Registry<T>> createRegistry(ResourceKey<Registry<T>> key) {
        Registry<T> registry = FabricRegistryBuilder.createSimple(key).buildAndRegister();
        return () -> registry;
    }

    @Override
    public <T> void register(ResourceKey<Registry<T>> key, ResourceLocation name,
                             Supplier<Registry<T>> registry, Supplier<T> factory) {
        Registry.register(registry.get(), name, factory.get());
    }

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
     * Check if game tests are enabled.
     *
     * @return True if game tests are enabled, false otherwise.
     */
    @Override
    public boolean isGameTestEnabled() {
        return false;
    }
}
