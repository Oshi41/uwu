package o41i.uwu.network;

import com.google.common.collect.*;
import net.minecraft.server.MinecraftServer;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.*;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

/** One live index per server, shared by every dimension. All mutations originate in WireNetwork. */
public final class WireNetworkManager {
    public interface Owner {
        WireNetworkManager uwu$networks();
    }

    public static WireNetworkManager get(MinecraftServer server) {
        return ((Owner) server).uwu$networks();
    }

    // The same association can be present in several networks or under several source keys.
    private static final class Index<K, V> {
        private final Multiset<Map.Entry<K, V>> counts = HashMultiset.create();
        private final SetMultimap<K, V> entries = HashMultimap.create();
        private final SetMultimap<K, V> view = Multimaps.unmodifiableSetMultimap(entries);

        void change(K key, V value, boolean add) {
            var pair = Map.entry(key, value);
            if (add) {
                if (counts.add(pair, 1) == 0) entries.put(key, value);
            } else if (counts.remove(pair, 1) == 1) {
                entries.remove(key, value);
            }
        }
    }

    private final Index<ItemStackSource, iUniStorage<?>> items = new Index<>();
    private final Index<EntitySource<?>, iUniStorage<?>> entities = new Index<>();
    private final Index<BlockSource, iUniStorage<?>> nodes = new Index<>();
    private final Index<iUniStorage<?>, iUniStorage<?>> connections = new Index<>();
    private final Index<iSource<?>, WireNetwork> sources = new Index<>();
    private final Index<iUniStorage<?>, WireNetwork> storages = new Index<>();
    private final SetMultimap<ChunkSource, WireNetwork> saved = HashMultimap.create();

    public SetMultimap<ItemStackSource, iUniStorage<?>> items() { return items.view; }
    public SetMultimap<EntitySource<?>, iUniStorage<?>> entities() { return entities.view; }
    public SetMultimap<BlockSource, iUniStorage<?>> nodes() { return nodes.view; }
    public SetMultimap<iUniStorage<?>, iUniStorage<?>> connections() { return connections.view; }

    public Set<WireNetwork> from(iSource<?> source) { return sources.view.get(source); }
    public Set<WireNetwork> from(iUniStorage<?> storage) { return storages.view.get(storage); }

    /** Includes networks whose part of this chunk is currently unloaded. */
    public Set<WireNetwork> savedIn(ChunkSource chunk) {
        return Collections.unmodifiableSet(saved.get(chunk));
    }

    void remember(WireNetwork network, ChunkSource chunk) {
        saved.put(chunk, network);
    }

    void forget(WireNetwork network, ChunkSource chunk) {
        saved.remove(chunk, network);
    }

    public void chunkChanged(ChunkSource chunk, boolean loaded) {
        // Activation and unload change only the live index, never saved membership.
        for (var network : saved.get(chunk)) {
            if (loaded) network.activate(chunk);
            else network.remove(chunk);
        }
    }

    void chunk(WireNetwork network, ChunkSource chunk, boolean add) {
        sources.change(chunk, network, add);
    }

    void endpoint(WireNetwork network, iSource<?> source, iUniStorage<?> storage, boolean add) {
        switch (source) {
            case ItemStackSource stack -> items.change(stack, storage, add);
            case EntitySource<?> entity -> entities.change(entity, storage, add);
            case BlockSource block -> {
                nodes.change(block, storage, add);
                chunk(network, new ChunkSource(block.owner().level(), block.owner().pos()), add);
            }
            default -> {}
        }
        sources.change(source, network, add);
        storages.change(storage, network, add);
    }

    void connection(iUniStorage<?> from, iUniStorage<?> to, boolean add) {
        connections.change(from, to, add);
    }
}
