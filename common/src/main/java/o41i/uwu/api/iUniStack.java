package o41i.uwu.api;

import net.minecraft.resources.ResourceLocation;

public interface iUniStack<T> {
    ResourceLocation resourceId();

    T underlying();

    long amount();

    long max();

    iUniStack<T> copy();

    default boolean isEmpty() {
        return amount() <= 0;
    }
}
