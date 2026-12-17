package o41i.uwu.events;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.NewRegistryEvent;
import net.minecraftforge.registries.RegistryBuilder;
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

        FMLJavaModLoadingContext.get().getModEventBus().register(this);
    }

    @SubscribeEvent
    public void handleNewRegistry(NewRegistryEvent event) {
        FMLJavaModLoadingContext.get().getModEventBus().unregister(this);

        var supplier = event.create(new RegistryBuilder<T>().setName(key.location()).hasTags());

        refHolder.with(() -> {
            var reg = supplier.get();
            if (reg == null) return null;

            var desired = BuiltInRegistries.REGISTRY.get(reg.getRegistryName());
            return (Registry<T>) desired;
        });
    }
}
