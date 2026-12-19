package o41i.uwu.api.registry;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * A live registry lookup, including entries registered after this reference was created.
 */
public interface iRef<T> extends Supplier<T> {

    ResourceKey<T> fullId();

    default ResourceLocation id() {
        return fullId().location();
    }

    /**
     * Returns null while the entry is absent, even for registries with a default value.
     */
    @Nullable
    @Override
    T get();

    /**
     * Registers the entry if not already present.
     * @return this reference, for chaining
     */
    iRef<T> register(Supplier<? extends T> createInstance);

    /** True if the entry currently exists in the registry. */
    default boolean isPresent() {
        return get() != null;
    }
}
