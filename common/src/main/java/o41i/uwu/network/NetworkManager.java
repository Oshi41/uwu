package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.SetMultimap;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.iSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Owns persisted networks and indexes direct and indirect source membership.
 */
public final class NetworkManager extends SavedData implements iNetworkManager {
    final ServerLevel level;
    private static final Comparator<Network> SURVIVOR_PRIORITY = Comparator
            .comparingLong((Network network) -> network.id().ticks())
            .thenComparing(Comparator.comparingInt(Network::size).reversed())
            .thenComparingLong(network -> network.id().position().toLong());

    private final SetMultimap<iSource<?>, Network> networksBySource = HashMultimap.create();

    public static NetworkManager create(ServerLevel level) {
        var factory = new Factory<>(() -> new NetworkManager(level),
                (tag, registries) -> {
                    var manager = new NetworkManager(level);
                    manager.loadAdditional(tag, registries);
                    return manager;
                }, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        return level.getDataStorage().computeIfAbsent(factory, UwuModCommon.MOD_ID + "-networks");
    }

    NetworkManager(ServerLevel level) {
        this.level = level;
    }

    @Override
    public MinecraftServer server() {
        return level == null ? null : level.getServer();
    }

    @Override
    public Stream<iNetwork> fromSource(iSource<?> source) {
        // Event callbacks may unregister the very source being dispatched.
        return List.<iNetwork>copyOf(networksBySource.get(source)).stream();
    }

    @Override
    public iNetwork create(BlockPos pos) {
        return create(new NetworkKey(new ChunkPos(pos), level.getGameTime()));
    }

    Network create(NetworkKey id) {
        return new Network(this, id) {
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
        };
    }

    @Nullable
    @Override
    public BlockState loadedState(BlockPos pos) {
        if (level == null)
            return null;

        var chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()));
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    public void onBlockChanged(BlockPos pos, BlockState before, BlockState after) {
        var source = new BlockSource(level, pos);
        if (Network.isWire(after)) {
            wireNetwork(pos, source, after).onBlockChanged(source, before, after);
            return;
        }
        if (!after.hasBlockEntity() && !networksBySource.containsKey(source)) return;
        var affected = new LinkedHashSet<>(networksBySource.get(source));
        if (after.hasBlockEntity() && before.getBlock() != after.getBlock()) {
            for (var direction : Direction.values()) {
                var neighbour = pos.relative(direction);
                var state = loadedState(neighbour);
                if (state != null && Network.isWire(state))
                    affected.addAll(networksBySource.get(new BlockSource(level, neighbour)));
            }
        }
        for (var network : affected) network.onBlockChanged(source, before, after);
    }

    public void onChunkLoaded(ChunkPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) return;

        var wires = new LinkedHashSet<BlockPos>();
        int minX = pos.getMinBlockX();
        int maxX = pos.getMaxBlockX();
        int minZ = pos.getMinBlockZ();
        int maxZ = pos.getMaxBlockZ();
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            BlockPos blockPos = blockEntity.getBlockPos();
            BlockState state = loadedState(blockPos);
            if (state != null && Network.isWire(state)) {
                wires.add(blockPos.immutable());
                continue;
            }
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = blockPos.relative(direction);
                if (neighbour.getX() >= minX && neighbour.getX() <= maxX
                        && neighbour.getZ() >= minZ && neighbour.getZ() <= maxZ) continue;
                BlockState neighbourState = loadedState(neighbour);
                if (neighbourState != null && Network.isWire(neighbourState))
                    wires.add(neighbour.immutable());
            }
        }

        for (BlockPos wirePos : wires) {
            BlockState state = loadedState(wirePos);
            if (state != null && Network.isWire(state)) onBlockChanged(wirePos, state, state);
        }
    }

    private iNetwork wireNetwork(BlockPos pos, BlockSource source, BlockState state) {
        var connected = new LinkedHashSet<>(networksBySource.get(source));
        var routes = new WireRoutes(this::wireCell);
        for (var face : MultifaceBlock.availableFaces(state)) {
            routes.neighbours(new WireRoutes.Track(pos, face), neighbour ->
                    connected.addAll(networksBySource.get(new BlockSource(level, neighbour.pos()))));
        }
        if (!connected.isEmpty()) return merge(connected);

        // An inventory can seed a new run, but cannot bridge separate wire runs.
        Network endpoint = null;
        for (var direction : Direction.values()) {
            var neighbour = pos.relative(direction);
            var networks = networksBySource.get(new BlockSource(level, neighbour));
            if (networks.isEmpty()) continue;
            var adjacent = loadedState(neighbour);
            if (adjacent == null || Network.isWire(adjacent) || !adjacent.hasBlockEntity()) continue;
            var candidate = Collections.min(networks, SURVIVOR_PRIORITY);
            if (endpoint == null || SURVIVOR_PRIORITY.compare(candidate, endpoint) < 0) endpoint = candidate;
        }
        return endpoint == null ? create(pos) : endpoint;
    }

    private WireRoutes.Cell wireCell(BlockPos pos) {
        var state = loadedState(pos);
        if (state == null) return WireRoutes.Cell.CLOSED;
        if (state.isAir()) return WireRoutes.Cell.AIR;
        return Network.isWire(state) ? new WireRoutes.Cell(false, MultifaceBlock.availableFaces(state))
                : WireRoutes.Cell.CLOSED;
    }

    Network merge(Set<Network> connected) {
        var survivor = Collections.min(connected, SURVIVOR_PRIORITY);
        for (var network : connected) {
            if (network != survivor) survivor.absorb(network);
        }
        return survivor;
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
        tag.put("networks", networks);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        networksBySource.clear();
        for (var entry : tag.getList("networks", Tag.TAG_COMPOUND)) {
            create(new NetworkKey()).loadAdditional((CompoundTag) entry, registries, server);
        }
        setDirty(false);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        loadAdditional(tag, registries, server());
    }
}
