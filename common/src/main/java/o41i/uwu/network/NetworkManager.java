package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.Container;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.*;
import o41i.uwu.wire.WireBlock;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Owns persisted networks and indexes each network's source registrations. */
public final class NetworkManager extends SavedData implements iNetworkManager {
    final Level level;
    private final Map<NetworkKey, Network> perName = new HashMap<>();
    private final Multimap<ChunkSource, iNetwork> perChunk = HashMultimap.create();
    private final Multimap<BlockSource, iNetwork> perBlock = HashMultimap.create();
    private final Multimap<EntitySource<?>, iNetwork> perEntity = HashMultimap.create();
    private final Multimap<ItemStackSource, iNetwork> perItem = HashMultimap.create();
    private final Map<ChunkSource, Map<iNetwork, Integer>> chunkReferences = new HashMap<>();
    private final Map<EntitySource<?>, ChunkSource> entityChunks = new HashMap<>();

    private void requireServerThread() {
        NetworkThread.requireServerThread(level);
    }

    public static NetworkManager create(ServerLevel level) {
        var factory = new Factory<>(() -> new NetworkManager(level),
                (tag, registries) -> new NetworkManager(level, tag, registries),
                DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        return level.getDataStorage().computeIfAbsent(factory, UwuModCommon.MOD_ID + "-networks");
    }

    NetworkManager(Level level) {
        this.level = level;
    }

    private NetworkManager(Level level, CompoundTag tag, HolderLookup.Provider registries) {
        this(level);
        loadAdditional(tag, registries);
    }

    /** Return the existing network at this creation key, or create and index it. */
    public Network create(ChunkPos position) {
        requireServerThread();
        var id = new NetworkKey(position, level.getGameTime());
        var existing = perName.get(id);
        if (existing != null) return existing;

        return createNew(position);
    }

    private Network createNew(ChunkPos position) {
        long ticks = level.getGameTime();
        var id = new NetworkKey(position, ticks);
        while (perName.containsKey(id)) id = new NetworkKey(position, ++ticks);

        var network = new Network(this, id);
        registerNetwork(network);
        setDirty();
        return network;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        requireServerThread();
        var savedNetworks = new ListTag();
        for (var network : perName.values()) {
            var data = new CompoundTag();
            network.saveAdditional(data, registries);
            savedNetworks.add(data);
        }
        tag.remove("networks");
        if (!savedNetworks.isEmpty()) tag.put("networks", savedNetworks);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        requireServerThread();
        for (var network : List.copyOf(perName.values())) {
            removeSources(network, network.getAllNodes().toList());
        }
        perName.clear();
        if (!tag.contains("networks", Tag.TAG_LIST)) return;

        for (var raw : tag.getList("networks", Tag.TAG_COMPOUND)) {
            var data = (CompoundTag) raw;
            var network = new Network(this, new NetworkKey());
            network.loadAdditional(data, registries);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        saveAdditional(tag, registries);
        return tag;
    }

    void sourceAdded(Network network, iSource<?> source) {
        switch (source) {
            case ChunkSource chunk -> changeChunk(chunk, network, 1);
            case BlockSource block -> {
                perBlock.put(block, network);
                changeChunk(new ChunkSource(block.get().level(), new ChunkPos(block.get())), network, 1);
            }
            case EntitySource<?> entity -> {
                perEntity.put(entity, network);
                var chunk = new ChunkSource(entity.get().level(), entity.get().chunkPosition());
                entityChunks.putIfAbsent(entity, chunk);
                changeChunk(chunk, network, 1);
            }
            case ItemStackSource item -> perItem.put(item, network);
            default -> throw new IllegalArgumentException("Unsupported source: " + source.getClass().getName());
        }
        setDirty();
    }

    void registerNetwork(Network network) {
        var previous = perName.put(network.id(), network);
        if (previous != null && previous != network) {
            removeSources(previous, previous.getAllNodes().toList());
        }
    }

    void unregisterNetwork(Network network) {
        perName.remove(network.id(), network);
    }

    void sourceRemoved(Network network, iSource<?> source) {
        switch (source) {
            case ChunkSource chunk -> changeChunk(chunk, network, -1);
            case BlockSource block -> {
                perBlock.remove(block, network);
                changeChunk(new ChunkSource(block.get().level(), new ChunkPos(block.get())), network, -1);
            }
            case EntitySource<?> entity -> {
                perEntity.remove(entity, network);
                var chunk = entityChunks.get(entity);
                if (chunk != null) changeChunk(chunk, network, -1);
                if (perEntity.get(entity).isEmpty()) entityChunks.remove(entity);
            }
            case ItemStackSource item -> perItem.remove(item, network);
            default -> throw new IllegalArgumentException("Unsupported source: " + source.getClass().getName());
        }
        setDirty();
    }

    void entityMoved(Network network, EntitySource<?> entity) {
        requireServerThread();
        if (entity.get() == null) return;
        var previous = entityChunks.get(entity);
        var next = new ChunkSource(entity.get().level(), entity.get().chunkPosition());
        if (previous != null && previous.equals(next)) return;
        if (previous == null) previous = next;
        for (var registered : List.copyOf(perEntity.get(entity))) {
            changeChunk(previous, registered, -1);
            changeChunk(next, registered, 1);
        }
        entityChunks.put(entity, next);
        setDirty();
    }

    void removeSources(Network network, Collection<iSource<?>> sources) {
        for (var source : sources) sourceRemoved(network, source);
    }

    private void changeChunk(ChunkSource chunk, iNetwork network, int amount) {
        var references = chunkReferences.computeIfAbsent(chunk, ignored -> new HashMap<>());
        int next = references.getOrDefault(network, 0) + amount;
        if (next <= 0) {
            references.remove(network);
            perChunk.remove(chunk, network);
            if (references.isEmpty()) chunkReferences.remove(chunk);
        } else {
            references.put(network, next);
            perChunk.put(chunk, network);
        }
    }

    @Override
    public void onBlockCreated(Level level, BlockPos pos, BlockState state) {
        requireServerThread();
        if (level != this.level) return;

        if (isWire(state)) {
            var source = new BlockSource(level, pos);
            var network = fromSource(source).findFirst().orElseGet(() -> adjacentNetwork(level, pos, state));
            if (network == null) network = createNew(new ChunkPos(pos));
            network.add(source);

            for (var direction : Direction.values()) {
                var adjacent = pos.relative(direction);
                var adjacentState = level.getBlockState(adjacent);
                var adjacentEntity = level.getBlockEntity(adjacent);
                if (MultifaceBlock.hasFace(state, direction)
                        || isInventory(adjacentState, adjacentEntity)) {
                    registerInventory(network, adjacent, adjacentState, adjacentEntity);
                }
            }
            return;
        }

        var entity = level.getBlockEntity(pos);
        if (isInventory(state, entity)) {
            var network = adjacentNetwork(level, pos, state);
            if (network != null) registerInventory(network, pos, state, entity);
        }
    }

    @Override
    public void onBlockChanged(Level level, BlockPos pos, BlockState oldState, BlockState newState) {
        requireServerThread();
        if (level != this.level) return;

        if (isWire(oldState) && isWire(newState)) {
            for (var direction : Direction.values()) {
                if (MultifaceBlock.hasFace(oldState, direction)
                        && !MultifaceBlock.hasFace(newState, direction)) {
                    var inventoryPos = pos.relative(direction);
                    var inventorySource = new BlockSource(level, inventoryPos);
                    for (var network : fromSource(inventorySource).toList()) network.remove(inventorySource);
                }
            }
            onBlockCreated(level, pos, newState);
            return;
        }
        if (oldState.getBlock() != newState.getBlock()) onBlockRemoved(level, pos, oldState);
        onBlockCreated(level, pos, newState);
    }

    @Override
    public void onBlockRemoved(Level level, BlockPos pos, BlockState state) {
        requireServerThread();
        if (level != this.level) return;
        var source = new BlockSource(level, pos);
        for (var network : fromSource(source).toList()) network.remove(source);
    }

    private iNetwork adjacentNetwork(Level level, BlockPos pos, BlockState state) {
        boolean wire = isWire(state);
        for (var direction : Direction.values()) {
            var adjacent = pos.relative(direction);
            var adjacentState = level.getBlockState(adjacent);
            boolean touchesNetwork;
            if (wire) {
                touchesNetwork = isWire(adjacentState)
                        ? wiresConnect(state, adjacentState, direction)
                        : isInventory(adjacentState, level.getBlockEntity(adjacent));
            } else {
                touchesNetwork = isWire(adjacentState);
            }
            if (!touchesNetwork) continue;

            var network = fromSource(new BlockSource(level, adjacent)).findFirst().orElse(null);
            if (network != null) return network;

            if (isWire(adjacentState)) {
                network = fromSource(new ChunkSource(level, adjacent)).findFirst().orElse(null);
                if (network != null) return network;
            }
        }
        return null;
    }

    private boolean wiresConnect(BlockState state, BlockState adjacent, Direction along) {
        for (var face : Direction.values()) {
            if (face.getAxis() != along.getAxis()
                    && MultifaceBlock.hasFace(state, face)
                    && MultifaceBlock.hasFace(adjacent, face)) return true;
        }
        return false;
    }

    private boolean isWire(BlockState state) {
        return state.getBlock() instanceof WireBlock || state.is(UwuModCommon.WireBlocks);
    }

    private void registerInventory(iNetwork network, BlockPos pos, BlockState state, BlockEntity entity) {
        if (!isInventory(state, entity)) return;

        var source = new BlockSource(level, pos);
        if (entity instanceof iUniStorage<?> storage) network.add(source, storage);
        else network.add(source);
    }

    private boolean isInventory(BlockState state, BlockEntity entity) {
        return state.hasBlockEntity() || entity instanceof Container || entity instanceof iUniStorage<?>;
    }

    @Override
    public void onChunkLoaded(Level level, ChunkPos pos) {
        requireServerThread();
        // Registrations remain indexed while chunks are inactive.
    }

    @Override
    public void onChunkUnloaded(Level level, ChunkPos pos) {
        requireServerThread();
        // Keep saved membership available for the next chunk load.
    }

    @Override
    public void onNeighbourUpdated(Level level, BlockPos pos, BlockState state,
                                   Block neighbourBlock, BlockPos neighbourPos, boolean movedByPiston) {
        requireServerThread();
        if (level != this.level) return;

        onBlockCreated(level, pos, state);
        onBlockCreated(level, neighbourPos, level.getBlockState(neighbourPos));
    }

    @Override
    public void onEntityMoved(Level level, iSource<?> source) {
        requireServerThread();
        if (level != this.level || !(source instanceof EntitySource<?> entity)) return;
        for (var network : fromSource(entity).toList()) network.update(entity);
    }

    @Override
    public iNetwork fromName(NetworkKey key) {
        return perName.get(key);
    }

    @Override
    public Stream<iNetwork> fromSource(iSource<?> source) {
        return switch (source) {
            case ItemStackSource item -> List.copyOf(perItem.get(item)).stream();
            case BlockSource block -> List.copyOf(perBlock.get(block)).stream();
            case ChunkSource chunk -> List.copyOf(perChunk.get(chunk)).stream();
            case EntitySource<?> entity -> List.copyOf(perEntity.get(entity)).stream();
            default -> Stream.empty();
        };
    }

}
