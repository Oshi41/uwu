package o41i.uwu.api.network;

import com.google.common.collect.Multimap;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.*;

import java.util.Set;

/** Server-thread API. All collection views are live and read-only. */
public interface iNetwork {
    /** Active chunks only. */
    Set<ChunkSource> chunks();
    Multimap<ItemStackSource, iUniStorage<?>> items();
    Multimap<EntitySource<?>, iUniStorage<?>> entities();
    Multimap<BlockSource, iUniStorage<?>> nodes();
    Multimap<iUniStorage<?>, iUniStorage<?>> connections();

    boolean is(iSource<?> source);

    /** Activate a chunk, or associate one or more storage handles with an endpoint. */
    boolean add(iSource<?> source, iUniStorage<?>... storages);

    /** Recheck routes after wire changes or entity movement. */
    boolean update(iSource<?> source);

    /** Detach one storage without affecting the other handles registered for the source. */
    boolean remove(iSource<?> source, iUniStorage<?> storage);

    /** Forget an endpoint or unload a chunk while retaining membership and saved block positions. */
    boolean remove(iSource<?> source);
}
