package o41i.uwu.api.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Generic handle around a Minecraft registry.
 * Each id has one entry type. When requesting a narrower reference, the caller
 * must ensure that the registered value matches it. An id alone cannot verify V.
 *
 * @param <T> The registry entry type
 */
public interface iRegistry<T> {

    /**
     * The underlying vanilla registry key.
     */
    ResourceKey<? extends Registry<T>> key();

    /**
     * The mod id that owns this registry handle (or "minecraft" for vanilla).
     */
    default String namespace() {
        return this.key().registry().getNamespace();
    }

    /**
     * Creates a live reference to an entry. Does not register it.
     * The returned ref reflects the registry state at any time.
     */
    <V extends T> iRef<V> ref(ResourceLocation id);

    /**
     * Convenience overload using a path within this registry's namespace.
     */
    default <V extends T> iRef<V> ref(String path) {
        return ref(ResourceLocation.fromNamespaceAndPath(namespace(), path));
    }

    /**
     * Convenience overload for a ResourceKey.
     */
    default <V extends T> iRef<V> ref(ResourceKey<? extends T> key) {
        return ref(key.location());
    }

    /**
     * Registers (or returns existing) entry under the given id.
     */
    default <V extends T> iRef<V> register(ResourceLocation id, Supplier<? extends V> createInstance) {
        return this.<V>ref(id).register(createInstance);
    }

    /**
     * Convenience overload using a path within this registry's namespace.
     */
    default <V extends T> iRef<V> register(String path, Supplier<? extends V> createInstance) {
        return register(ResourceLocation.fromNamespaceAndPath(namespace(), path), createInstance);
    }

    /**
     * Registers using an already-built instance.
     */
    default iRef<T> register(ResourceLocation id, T instance) {
        return this.register(id, () -> instance);
    }

    /**
     * @return the current entry, or null if absent.
     */
    @Nullable
    default T get(ResourceLocation id) {
        return Optional.ofNullable(this.vanilla())
                .map(x -> x.get(id))
                .orElse(null);
    }

    /**
     * @return the current entry, or null if absent.
     */
    @Nullable
    default T get(ResourceKey<? extends T> key) {
        return get(key.location());
    }

    /**
     * @return true if the id is registered.
     */
    default boolean contains(ResourceLocation id) {
        return get(id) != null;
    }

    /**
     * @return true if the id is registered.
     */
    default boolean contains(ResourceKey<? extends T> key) {
        return contains(key.location());
    }

    /**
     * Snapshot of all currently registered ids.
     */
    Set<ResourceLocation> ids();

    /**
     * The vanilla registry if it exists, otherwise null.
     */
    @Nullable
    Registry<T> vanilla();
}
