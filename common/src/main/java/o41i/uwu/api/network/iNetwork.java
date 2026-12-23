package o41i.uwu.api.network;

import o41i.uwu.api.data.iNBT;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.*;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;
import java.util.stream.Stream;

/**
 * Explicit storage registrations and wire reachability for one server level.
 * Call on the server thread. Collection views are live and read-only.
 * Copy a view before iterating if the loop will change registrations.
 */
public interface iNetwork extends iNBT {
    NetworkKey id();
    Set<iSource<?>> dirty();
    Stream<iSource<?>> getAllNodes();
    Stream<iUniStorage<?>> getStorages(iSource<?> source);
    default Stream<iUniStorage<?>> getStorages(iSource<?> source, ResourceLocation resourceId) {
        if (resourceId == null) return Stream.empty();
        return getStorages(source).filter(storage -> resourceId.equals(storage.resourceId()));
    }
    Stream<iUniStorage<?>> getConnections(iUniStorage<?> from);

    default void add(iSource<?> source) {
        this.add(source, (iUniStorage<?>) null);
    }
    void add(iSource<?> source, iUniStorage<?> storage);

    default void add(iSource<?> source, iUniStorage<?>... storages) {
        if (storages == null) throw new IllegalArgumentException("Storages cannot be null");
        for (var storage : storages) this.add(source, storage);
    }

    default void remove(iSource<?> source) {
        this.remove(source, (iUniStorage<?>) null);
    }
    void remove(iSource<?> source, iUniStorage<?> storage);

    default void remove(iSource<?> source, iUniStorage<?>... storages) {
        if (storages == null) throw new IllegalArgumentException("Storages cannot be null");
        for (var storage : storages) this.remove(source, storage);
    }

    default void update(iSource<?> source) {
    }
}
