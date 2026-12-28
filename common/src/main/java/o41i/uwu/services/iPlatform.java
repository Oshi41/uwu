package o41i.uwu.services;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.iSource;
import o41i.uwu.transfer.fluid.FluidKey;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.function.Supplier;

public interface iPlatform {
    Path configDirectory();

    void registerConfigReloadListener(Runnable listener);

    String platform();

    boolean isModLoaded(String modId);

    CreativeModeTab.Builder creativeTabBuilder();

    <T, V extends T> Supplier<V> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<V> createInstance);

    <T> Supplier<Registry<T>> createRegistry(ResourceKey<? extends Registry<T>> key);

    @Nullable
    iUniStorage<ItemStack> itemStorage(iSource<?> source);

    @Nullable
    iUniStorage<FluidKey> fluidStorage(iSource<?> source);
}
