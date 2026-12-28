package o41i.uwu.platform;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.cap.FabricFluidStorage;
import o41i.uwu.cap.FabricItemStorage;
import o41i.uwu.services.iPlatform;
import o41i.uwu.transfer.fluid.FluidKey;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.function.Supplier;

public class FabricPlatformHelper implements iPlatform {

    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public void registerConfigReloadListener(Runnable listener) {
        UwuModCommon.LOG.warn("Fabric does not support mod configuration reload");
    }

    @Override
    public CreativeModeTab.Builder creativeTabBuilder() {
        return FabricItemGroup.builder();
    }

    @Override
    public String platform() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public <T, V extends T> Supplier<V> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<V> createInstance) {
        V value = Registry.register(registry.get(), id, createInstance.get());
        UwuModCommon.LOG.debug("Registered entity {} {}", registry.get(), id);
        return () -> value;
    }

    @Override
    public <T> Supplier<Registry<T>> createRegistry(ResourceKey<? extends Registry<T>> key) {
        var registry = FabricRegistryBuilder.createSimple((ResourceKey<Registry<T>>) key).buildAndRegister();
        UwuModCommon.LOG.debug("Registered registry {}", key);
        return () -> registry;
    }

    @Override
    public @Nullable iUniStorage<ItemStack> itemStorage(iSource<?> source) {
        if (!(source instanceof BlockSource block)) return null;

        var location = block.get();
        if (location == null || location.level() == null) return null;
        var storage = ItemStorage.SIDED.find(location.level(), location, null);
        return storage == null ? null : new FabricItemStorage(storage);
    }

    @Override
    public @Nullable iUniStorage<FluidKey> fluidStorage(iSource<?> source) {
        if (!(source instanceof BlockSource block)) return null;
        var location = block.get();
        if (location == null || location.level() == null) return null;
        var storage = FluidStorage.SIDED.find(location.level(), location, null);
        return storage == null ? null : new FabricFluidStorage(storage);
    }
}
