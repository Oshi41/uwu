package o41i.uwu.events;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import o41i.uwu.UwuMod;

import java.util.function.Supplier;

/** Registers only during the matching registry event, preserving the entry's concrete type. */
public final class RegisterItemEvent<T, V extends T> implements Supplier<V> {
    private Supplier<Registry<T>> registry;
    private final ResourceLocation id;
    private Supplier<V> factory;
    private V value;

    public RegisterItemEvent(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<V> factory) {
        this.id = id;
        this.factory = factory;
        this.registry = registry;

        UwuMod.MOD_BUS.register(this);
    }

    @SubscribeEvent
    public void onRegister(RegisterEvent event) {
        Registry<T> target = registry.get();
        if (target == null || !target.key().equals(event.getRegistryKey())) return;

        UwuMod.MOD_BUS.unregister(this);
        // The registry keeps this supplier after registration. Release the setup callbacks.
        Supplier<V> create = factory;
        registry = null;
        factory = null;
        event.register(target.key(), id, () -> value = create.get());
    }

    @Override
    public V get() {
        return value;
    }
}
