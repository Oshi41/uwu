package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.*;
import o41i.uwu.wire.WireBlock;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.stream.Stream;

/**
 * Network-local registrations that reactively maintain the manager's shared indexes.
 */
public class Network implements iNetwork {
    private final iNetworkManager manager;
    private final NetworkKey id;
    private final Multimap<iSource<?>, iUniStorage<?>> storagesBySource = HashMultimap.create();

    Network(iNetworkManager manager, NetworkKey id) {
        this.manager = manager;
        this.id = id;
    }

    protected void afterAdded(iSource<?> source, iUniStorage<?> storage) {

    }

    protected void afterRemoved(iSource<?> source, iUniStorage<?> storage) {

    }

    @Override
    public NetworkKey id() {
        return id;
    }

    @Override
    public @NotNull Iterator<iSource<?>> iterator() {
        return storagesBySource.keySet().iterator();
    }

    @Override
    public Stream<iUniStorage<?>> storages(iSource<?> source) {
        return storagesBySource.get(source).stream();
    }

    @Override
    public void onAdd(iSource<?> source, @Nullable iUniStorage<?> storage) {
        if (source == null) return;

        if (storage == null) {
            for (var st : UwuModCommon.wireStorages(source).toList()) {
                this.onAdd(source, st);
            }
        }

        if (storage != null && storagesBySource.put(source, storage)) {
            UwuModCommon.LOG.debug("Registered storage handle {} for source {}", storage, source);
            this.afterAdded(source, storage);

            if (source instanceof BlockSource bs) {
                this.onAdd(bs.asChunkSource(), storage);
            }

            this.discover(source);
        }
    }

    private void discover(iSource<?> source) {
        // todo implement!!!
    }

    @Override
    public void onRemoved(iSource<?> source, @Nullable iUniStorage<?> storage) {
        if (source == null || !storagesBySource.containsKey(source)) return;

        if (storage == null) {
            for (var st : storagesBySource.get(source)) {
                this.onRemoved(source, st);
            }
        }

        if (storage != null && storagesBySource.remove(source, storage)) {
            UwuModCommon.LOG.info("Removed storage {} from network {}", storage, this);
            this.afterRemoved(source, storage);

            if (source instanceof BlockSource bs) {
                this.onRemoved(bs.asChunkSource(), storage);
            }

            if (storagesBySource.containsKey(source) && storagesBySource.get(source).isEmpty()) {
                storagesBySource.removeAll(source);
                UwuModCommon.LOG.info("Removed source {} from network {}", source, this);
            }
        }
    }

    static boolean isWire(BlockState state) {
        return state.getBlock() instanceof WireBlock || state.is(UwuModCommon.WireBlocks);
    }

    @Override
    public void onBlockChanged(BlockSource source, BlockState oldState, BlockState newState) {
        if (oldState.getBlock() != newState.getBlock())
            onRemoved(source, null);

        if (isWire(newState)) {
            if (!this.storagesBySource.containsKey(source)) {
                this.onAdd(source, null);
            }
        } else if (newState.hasBlockEntity()) {
            onAdd(source, null);
        }
    }

    @Override
    public void onNeighbourChanged(BlockSource source, BlockSource neighbour, boolean movedByPiston) {
        // todo implement
    }

    @Override
    public void onLoad(ChunkSource chunkSource) {
        // todo implement
    }

    @Override
    public void onUnload(ChunkSource chunkSource) {
        for (var st : this.storages(chunkSource).toList()) {
            this.storagesBySource.remove(chunkSource, st);
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        this.id().saveAdditional(tag, registries);
        var nodes = new ListTag();

        for (var src : this) {
            var t = new CompoundTag();
            src.saveAdditional(t, registries);
            nodes.add(t);
        }

        tag.put("nodes", nodes);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        id.loadAdditional(tag, registries);

        if (tag.get("nodes") instanceof ListTag nodes) {
            for (Tag rawNode : nodes) {
                if (rawNode instanceof CompoundTag t) {
                    if (iSource.load(t, registries, server) instanceof iSource<?> source) {
                        this.onAdd(source, null);
                    }
                }
            }
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        throw new UnsupportedOperationException();
    }
}
