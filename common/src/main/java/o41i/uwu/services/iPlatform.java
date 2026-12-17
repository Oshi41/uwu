package o41i.uwu.services;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

public interface iPlatform {

    String platform();

    boolean isModLoaded(String modId);

    <T> Supplier<T> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<T> createInstance);

    <T> Supplier<Registry<T>> createRegistry(ResourceKey<? extends Registry<T>> key);
}
