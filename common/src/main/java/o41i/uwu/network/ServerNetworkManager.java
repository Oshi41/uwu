package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.SetMultimap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.wire.iWireBlock;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Stream;

/**
 * Owns persisted networks and the source-to-network membership index.
 *
 * <p>This manager is server authoritative: block callbacks update live membership here,
 * while {@link WireTopology} reparents connected wire components after changes.</p>
 */
public final class ServerNetworkManager extends SavedData implements iNetworkManager {
    private static final Comparator<iNetwork> SURVIVOR_PRIORITY = Comparator
            .comparingLong((iNetwork network) -> network.id().ticks())
            .thenComparing(Comparator.comparingInt(iNetwork::size).reversed())
            .thenComparingLong(network -> network.id().position().toLong());
    private final ServerLevel level;
    private final Thread ownerThread;
    private final LongOpenHashSet loadedChunks = new LongOpenHashSet();
    private final SetMultimap<iSource<?>, iNetwork> networksBySource = HashMultimap.create();
    private long sequence;

    ServerNetworkManager(ServerLevel level) {
        this.level = level;
        ownerThread = level == null ? Thread.currentThread() : level.getServer().getRunningThread();
    }

    public static iNetworkManager create(ServerLevel level) {
        var factory = new Factory<>(() -> new ServerNetworkManager(level),
                (tag, registries) -> {
                    var manager = new ServerNetworkManager(level);
                    manager.loadAdditional(tag, registries);
                    return manager;
                }, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        return level.getDataStorage().computeIfAbsent(factory, UwuModCommon.MOD_ID + "-networks");
    }

    @Override
    public boolean isOwnerThread() {
        return Thread.currentThread() == ownerThread;
    }

    @Override
    public ServerLevel level() {
        return level;
    }

    @Override
    public @Nullable MinecraftServer server() {
        return level == null ? null : level.getServer();
    }

    @Override
    public Stream<iNetwork> fromSource(iSource<?> source) {
        // Event callbacks may unregister the very source being dispatched.
        return List.copyOf(networksBySource.get(source)).stream();
    }

    @Override
    public @Nullable iNetwork fromWire(BlockPos pos, Direction face) {
        var source = new BlockSource(level, pos);
        for (var network : indexed(source)) {
            if (network.faces(source).contains(face)) return network;
        }
        return null;
    }

    @Override
    public iNetwork create(BlockPos pos) {
        return create(new NetworkKey(new ChunkPos(pos), level.getGameTime(), ++sequence));
    }

    iNetwork create(NetworkKey id) {
        return new ServerNetwork(id);
    }

    @Nullable
    @Override
    public BlockState loadedState(BlockPos pos) {
        if (level == null || !loadedChunks.contains(ChunkPos.asLong(pos)))
            return null;

        var chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()));
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    Set<iNetwork> indexed(iSource<?> source) {
        return networksBySource.get(source);
    }

    @Override
    public void onBlockChanged(BlockPos pos, BlockState before, BlockState after) {
        boolean wire = iWireBlock.is(before) || iWireBlock.is(after);
        if (!wire && networksBySource.isEmpty()) return;
        var source = new BlockSource(level, pos);
        if (!wire && !before.hasBlockEntity() && !after.hasBlockEntity()
                && before.isAir() == after.isAir() && !networksBySource.containsKey(source)) return;

        var affected = new LinkedHashSet<>(indexed(source));
        var seeds = new LinkedHashSet<BlockPos>();
        if (wire) seeds.add(pos.immutable());
        // A non-wire block can close or reopen the air gap of a convex bend.
        if (before.isAir() != after.isAir() || after.hasBlockEntity()) {
            for (var direction : Direction.values()) {
                var neighbour = pos.relative(direction);
                var adjacent = new BlockSource(level, neighbour);
                for (var network : indexed(adjacent)) {
                    if (network.faces(adjacent).isEmpty()) continue;
                    seeds.add(neighbour);
                    if (after.hasBlockEntity() && network.contacts(adjacent, source)) affected.add(network);
                }
            }
        }
        // Extending a run cannot cut an existing bend unless two wires border the air gap.
        if (before.isAir() && iWireBlock.is(after) && seeds.size() <= 2 && indexed(source).isEmpty()) {
            var faces = MultifaceBlock.availableFaces(after);
            if (faces.size() == 1) {
                var owners = new LinkedHashSet<iNetwork>();
                var routes = new WireRoutes(this::wireCell);
                routes.neighbours(new WireRoutes.Track(pos, faces.iterator().next()), track -> {
                    var block = new BlockSource(level, track.pos());
                    for (var network : indexed(block)) {
                        if (network.faces(block).contains(track.face())) owners.add(network);
                    }
                });
                if (owners.size() == 1) {
                    owners.getFirst().onBlockChanged(source, before, after);
                    return;
                }
            }
        }
        if (!wire) {
            for (var network : affected) network.onBlockChanged(source, before, after);
            if (before.isAir() == after.isAir() || seeds.size() < 2) return;
        } else if (before.getBlock() != after.getBlock()) {
            for (var network : List.copyOf(indexed(source))) network.onRemoved(source, null);
        }
        new WireTopology(this).rebuild(seeds, affected);
    }

    @Override
    public void onChunkLoaded(ChunkPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) return;
        loadedChunks.add(pos.toLong());
        var source = new ChunkSource(level, pos);
        var affected = Set.copyOf(indexed(source));
        for (var network : affected) network.onLoad(source);

        var seeds = boundaryWires(pos);
        for (var block : chunk.getBlockEntitiesPos()) {
            if (iWireBlock.is(chunk.getBlockState(block))) seeds.add(block.immutable());
        }
        new WireTopology(this).rebuild(seeds, affected);
    }

    @Override
    public void onChunkUnloaded(ChunkPos pos) {
        // The chunk may still be visible to getChunkNow during the status callback.
        loadedChunks.remove(pos.toLong());
        var source = new ChunkSource(level, pos);
        var affected = Set.copyOf(indexed(source));
        for (var network : affected) network.onUnload(source);
        new WireTopology(this).rebuild(boundaryWires(pos), affected);
    }

    private Set<BlockPos> boundaryWires(ChunkPos pos) {
        var seeds = new HashSet<BlockPos>();
        for (var side : Direction.Plane.HORIZONTAL) {
            var adjacent = new ChunkSource(level, new ChunkPos(pos.x + side.getStepX(), pos.z + side.getStepZ()));
            for (var network : indexed(adjacent)) {
                for (var source : network.inChunk(adjacent)) {
                    if (source instanceof BlockSource block && !network.faces(block).isEmpty()
                            && pos.equals(new ChunkPos(block.get().relative(side.getOpposite()))))
                        seeds.add(BlockPos.of(block.get().asLong()));
                }
            }
        }
        return seeds;
    }

    @Override
    public iNetwork merge(Set<iNetwork> connected) {
        // Prefer the oldest network, then the one with the most sources, so merges are
        // deterministic and preserve the most stable identity when several components join.
        var survivor = Collections.min(connected, SURVIVOR_PRIORITY);
        for (var network : connected) {
            if (network != survivor) survivor.absorb(network);
        }
        return survivor;
    }

    @Override
    public void markDirty() {
        setDirty();
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        var networks = new ListTag();
        for (var network : Set.copyOf(networksBySource.values())) {
            var entry = new CompoundTag();
            network.saveAdditional(entry, registries);
            networks.add(entry);
        }
        tag.putLong("sequence", sequence);
        tag.put("networks", networks);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        networksBySource.clear();
        sequence = tag.getLong("sequence");
        var keys = new HashSet<NetworkKey>();
        boolean migrated = false;
        for (var entry : tag.getList("networks", Tag.TAG_COMPOUND)) {
            var data = (CompoundTag) entry;
            var id = new NetworkKey();
            id.loadAdditional(data, registries);
            // Old saves can contain multiple networks created in the same chunk and tick.
            if (!keys.add(id)) {
                data = data.copy();
                do {
                    id = new NetworkKey(id.position(), id.ticks(), ++sequence);
                } while (!keys.add(id));
                id.saveAdditional(data, registries);
                migrated = true;
            }
            create(new NetworkKey()).loadAdditional(data, registries, server);
        }
        setDirty(migrated);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        loadAdditional(tag, registries, server());
    }

    /**
     * Only the server owns saved membership and the source-to-network index.
     */
    private final class ServerNetwork extends Network {
        ServerNetwork(NetworkKey id) {
            super(ServerNetworkManager.this, id);
        }

        @Override
        protected void afterAdd(iSource<?> source) {
            networksBySource.put(source, this);
            setDirty();
        }

        @Override
        protected void afterRemove(iSource<?> source) {
            if (!hasSource(source)) networksBySource.remove(source, this);
            setDirty();
        }
    }
}
