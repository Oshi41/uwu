package o41i.uwu.events;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;
import o41i.uwu.UwuMod;

import java.util.function.Supplier;

public class CreateRegistryEvent<T> implements Supplier<Registry<T>> {
    private final ResourceKey<? extends Registry<T>> key;
    private Registry<T> registry;

    @Override
    public Registry<T> get() {
        return registry;
    }

    public CreateRegistryEvent(ResourceKey<? extends Registry<T>> key) {
        this.key = key;

        UwuMod.MOD_BUS.register(this);
    }

    @SubscribeEvent
    public void handleNewRegistry(NewRegistryEvent event) {
        UwuMod.MOD_BUS.unregister(this);
        registry = event.create(new RegistryBuilder<>(key));
    }
}
