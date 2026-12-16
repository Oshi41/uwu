package o41i.uwu.api.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.UwuModCommon;

import java.util.Objects;
import java.util.function.Supplier;

record RegistryView<T>(ResourceKey<Registry<T>> id, Supplier<Registry<T>> registry) implements iRegistry<T> {
    @Override
    public iRef<T> get(ResourceLocation name) {
        return new Reference<>(ResourceKey.create(id, name), registry);
    }

    @Override
    public iRef<T> register(ResourceLocation name, Supplier<T> createInstance) {
        var reference = get(name);
        UwuModCommon.Platform.register(id, name, registry, Objects.requireNonNull(createInstance));
        return reference;
    }

    private record Reference<T>(ResourceKey<T> fullId, Supplier<Registry<T>> registry) implements iRef<T> {
        @Override
        public T get() {
            Registry<T> current = registry.get();
            return current == null ? null : current.getOptional(id()).orElse(null);
        }
    }
}
