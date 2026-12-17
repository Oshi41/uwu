package o41i.uwu.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import o41i.uwu.events.CreateRegistryEvent;
import o41i.uwu.events.RegisterItemEvent;
import o41i.uwu.services.iPlatform;

import java.util.function.Supplier;

public class NeoForgePlatformHelper implements iPlatform {
    @Override
    public String platform() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public <T> Supplier<T> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<T> createInstance) {
        return new RegisterItemEvent<>(registry, id, createInstance);
    }

    @Override
    public <T> Supplier<Registry<T>> createRegistry(ResourceKey<? extends Registry<T>> key) {
        return new CreateRegistryEvent<>(key);
    }
}
