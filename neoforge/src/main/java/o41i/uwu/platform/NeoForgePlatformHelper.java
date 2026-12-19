package o41i.uwu.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import o41i.uwu.events.CreateRegistryEvent;
import o41i.uwu.events.RegisterItemEvent;
import o41i.uwu.services.iPlatform;

import java.util.function.Supplier;

public class NeoForgePlatformHelper implements iPlatform {
    private IEventBus modBus;

    public void bind(IEventBus bus) {
        modBus = bus;
    }

    @Override
    public String platform() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public <T, V extends T> Supplier<V> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<V> createInstance) {
        return new RegisterItemEvent<>(modBus, registry, id, createInstance);
    }

    @Override
    public <T> Supplier<Registry<T>> createRegistry(ResourceKey<? extends Registry<T>> key) {
        return new CreateRegistryEvent<>(key);
    }
}
