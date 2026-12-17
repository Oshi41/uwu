package o41i.uwu.events;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;
import o41i.uwu.api.data.RefHolder;

import java.util.function.Supplier;

public class CreateRegistryEvent<T> implements Supplier<Registry<T>> {
    private final ResourceKey<? extends Registry<T>> key;
    private final RefHolder<Registry<T>> refHolder = new RefHolder<>();

    @Override
    public Registry<T> get() {
        return refHolder.get();
    }

    public CreateRegistryEvent(ResourceKey<? extends Registry<T>> key) {
        this.key = key;

        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void handleNewRegistry(NewRegistryEvent event) {
        NeoForge.EVENT_BUS.unregister(this);

        final var supplier = event.create(new RegistryBuilder<>(key));

        refHolder.with(() -> {
            var desired = BuiltInRegistries.REGISTRY.get(supplier.key().registry());
            return (Registry<T>) desired;
        });
    }
}
