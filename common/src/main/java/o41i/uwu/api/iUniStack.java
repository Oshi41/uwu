package o41i.uwu.api;

import o41i.uwu.api.transfer.iWireResource;

public interface iUniStack<T> {
    iWireResource<T> resource();

    T underlying();

    long amount();

    long max();

    iUniStack<T> copy();

    default boolean isEmpty() {
        return amount() <= 0;
    }
}
