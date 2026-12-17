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
 * Instances are typically obtained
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
    default iRef<T> ref(ResourceLocation id) {
        return this.ref(ResourceKey.create(this.key(), id));
    }

    /**
     * Convenience overload using a path within this registry's namespace.
     */
    default iRef<T> ref(String path) {
        return ref(ResourceLocation.fromNamespaceAndPath(namespace(), path));
    }

    /**
     * Convenience overload for a ResourceKey.
     */
    iRef<T> ref(ResourceKey<T> key);

    /**
     * Registers (or returns existing) entry under the given id.
     */
    iRef<T> register(ResourceLocation id, Supplier<T> createInstance);

    /**
     * Convenience overload using a path within this registry's namespace.
     */
    default iRef<T> register(String path, Supplier<T> createInstance) {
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
    default T get(ResourceKey<T> key) {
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
    default boolean contains(ResourceKey<T> key) {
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