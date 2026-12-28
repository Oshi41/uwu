package o41i.uwu.api.transfer;

import net.minecraft.resources.ResourceLocation;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.iSource;
import org.jetbrains.annotations.Nullable;

public interface iWireResource<T> {
    // resource ID
    ResourceLocation id();

    // resource color
    int color();

    /**
     * Trying to create a uni storage for the given source.
     *
     * @param source - the source to create the uni storage for
     * @return - the uni storage created for the given source, or null if failed
     */
    @Nullable
    iUniStorage<T> create(iSource<?> source);
}
