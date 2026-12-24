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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.iSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Owns persisted networks and indexes direct and indirect source membership.
 */
public final class NetworkManager extends SavedData implements iNetworkManager {
    final ServerLevel level;
    private final SetMultimap<iSource<?>, iNetwork> networksBySource = HashMultimap.create();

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
        return List.copyOf(networksBySource.get(source)).stream();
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
        boolean wire = Network.isWire(after);
        if (!wire && !after.hasBlockEntity() && !networksBySource.containsKey(source)) return;
        var affected = new HashSet<>(networksBySource.get(source));
        if (wire && affected.isEmpty()) {
            var adjacent = adjacentNetwork(pos);
            affected.add(adjacent == null ? create(pos) : adjacent);
        } else if (!wire && after.hasBlockEntity() && before.getBlock() != after.getBlock()) {
            for (var direction : Direction.values()) {
                var neighbour = pos.relative(direction);
                var state = loadedState(neighbour);
                if (state != null && Network.isWire(state))
                    affected.addAll(networksBySource.get(new BlockSource(level, neighbour)));
            }
        }
        for (var network : affected) network.onBlockChanged(source, before, after);
    }

    @Nullable
    private iNetwork adjacentNetwork(BlockPos pos) {
        iNetwork endpoint = null;
        for (var direction : Direction.values()) {
            var neighbour = pos.relative(direction);
            var networks = networksBySource.get(new BlockSource(level, neighbour));
            if (networks.isEmpty()) continue;
            var state = loadedState(neighbour);
            if (state == null) continue;
            if (Network.isWire(state)) return networks.iterator().next();
            if (state.hasBlockEntity()) endpoint = networks.iterator().next();
        }
        return endpoint;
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
