package o41i.uwu.events;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegisterEvent;

import java.util.Objects;
import java.util.function.Supplier;

/** Registers only during the matching registry event, preserving the entry's concrete type. */
public final class RegisterItemEvent<T, V extends T> implements Supplier<V> {
    private final ResourceLocation id;
    private V value;

    public RegisterItemEvent(IEventBus bus, Supplier<Registry<T>> registry, ResourceLocation id, Supplier<V> factory) {
        this.id = id;
        bus.addListener((RegisterEvent event) -> {
            Registry<T> target = registry.get();
            if (target != null && target.key().equals(event.getRegistryKey())) {
                event.register(target.key(), id, () -> value = factory.get());
            }
        });
    }

    @Override
    public V get() {
        return Objects.requireNonNull(value, () -> "Entry requested before registration: " + id);
    }
}
