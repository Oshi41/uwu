package o41i.uwu.services;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;

import java.util.function.Supplier;

public interface iPlatform {

    String platform();

    boolean isModLoaded(String modId);

    CreativeModeTab.Builder creativeTabBuilder();

    <T, V extends T> Supplier<V> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<V> createInstance);

    <T> Supplier<Registry<T>> createRegistry(ResourceKey<? extends Registry<T>> key);
}
