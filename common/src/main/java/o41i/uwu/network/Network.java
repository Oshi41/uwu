package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.SetMultimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.MultifaceBlock;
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

import java.util.*;
import java.util.stream.Stream;

/**
 * Source identity survives chunk unloads independently of runtime storage handles.
 */
public abstract class Network implements iNetwork {
    private final iNetworkManager manager;
    private final NetworkKey id;
    private final Map<iSource<?>, Node> perSource = new HashMap<>();
    private final SetMultimap<ChunkSource, iSource<?>> sourcesByChunk = HashMultimap.create();

    private static final class Node {
        private ChunkSource chunk;
        private boolean automatic;
        private boolean legacyBlock;
        private Set<Direction> faces = Set.of();
        private final Set<Handle> handles = new HashSet<>();

        private boolean add(iUniStorage<?> storage, boolean supplied) {
            if (handles.contains(new Handle(storage, true))) return false;
            if (!handles.add(new Handle(storage, supplied))) return false;
            // Promoting a discovered handle to manual ownership keeps the same live handle.
            return !supplied || !handles.remove(new Handle(storage, false));
        }
    }

    private record Handle(iUniStorage<?> storage, boolean supplied) {
    }

    Network(iNetworkManager manager, NetworkKey id) {
        this.manager = manager;
        this.id = id;
    }

    protected abstract void afterAdd(iSource<?> source);

    protected abstract void afterRemove(iSource<?> source);

    protected void afterAdd(iSource<?> source, @NotNull iUniStorage<?> storage) {
    }

    protected void afterRemove(iSource<?> source, @NotNull iUniStorage<?> storage) {
    }

    boolean hasSource(iSource<?> source) {
        return perSource.containsKey(source) || sourcesByChunk.containsKey(source);
    }

    int size() {
        return perSource.size();
    }

    void absorb(Network other) {
        for (var source : List.copyOf(other.perSource.keySet())) {
            var original = other.perSource.get(source);
            var prior = perSource.get(source);
            var target = register(source);
            if (prior == null) target.legacyBlock = original.legacyBlock;
            target.automatic = original.automatic && (prior == null || prior.automatic);
            if (!original.faces.isEmpty()) target.faces = original.faces;
            for (var handle : original.handles) {
                // Shared inventories can have a different adapter for the same resource in each network.
                if (!handle.supplied() && target.handles.stream().anyMatch(existing ->
                        !existing.supplied() && existing.storage().resourceId().equals(handle.storage().resourceId())))
                    continue;
                if (target.add(handle.storage(), handle.supplied())) afterAdd(source, handle.storage());
            }
            other.onRemoved(source, null);
        }
    }

    @Override
    public NetworkKey id() {
        return id;
    }

    @Override
    public @NotNull Iterator<iSource<?>> iterator() {
        return Collections.unmodifiableSet(perSource.keySet()).iterator();
    }

    @Override
    public Stream<iUniStorage<?>> storages(iSource<?> source) {
        var node = perSource.get(source);
        return node == null ? Stream.empty() : List.copyOf(node.handles).stream().map(Handle::storage);
    }

    @Override
    public void onAdd(iSource<?> source, @Nullable iUniStorage<?> storage) {
        if (source instanceof ChunkSource && storage != null)
            throw new IllegalArgumentException("A chunk cannot hold storage");
        var node = register(source);
        node.automatic = false;
        node.legacyBlock = false;
        if (storage == null) discover(source);
        else if (node.add(storage, true)) afterAdd(source, storage);
    }

    private Node register(iSource<?> source) {
        var node = perSource.get(source);
        if (node == null) {
            node = new Node();
            perSource.put(source, node);
            afterAdd(source);
            if (source instanceof BlockSource block) attach(source, node, block.asChunkSource());
        }
        if (source instanceof EntitySource<?> entity && entity.get() != null) {
            var chunk = new ChunkSource(entity.get().level(), entity.get().chunkPosition());
            if (!chunk.equals(node.chunk)) attach(source, node, chunk);
        }
        return node;
    }

    private void attach(iSource<?> source, Node node, ChunkSource chunk) {
        if (node.chunk != null) detach(node.chunk, source);
        node.chunk = chunk;
        sourcesByChunk.put(chunk, source);
        if (sourcesByChunk.get(chunk).size() == 1) afterAdd(chunk);
    }

    private void detach(ChunkSource chunk, iSource<?> source) {
        if (sourcesByChunk.remove(chunk, source) && !sourcesByChunk.containsKey(chunk))
            afterRemove(chunk);
    }

    private void discover(iSource<?> source) {
        if (source instanceof ChunkSource) return;
        if (source instanceof BlockSource block) {
            var state = manager.loadedState(block.get());
            if (state == null) return;
            if (isWire(state)) {
                var node = perSource.get(block);
                if (node.faces.isEmpty()) node.faces = MultifaceBlock.availableFaces(state);
                for (var direction : Direction.values()) {
                    var neighbour = block.move(direction);
                    if (contacts(block, neighbour)) refreshNeighbour(neighbour);
                }
                return;
            }
        }
        if (source instanceof EntitySource<?> entity && entity.get() == null) return;
        refreshStorage(source);
    }

    private void refreshStorage(iSource<?> source) {
        replaceDiscovered(source, UwuModCommon.wireStorages(source).toList());
    }

    private void replaceDiscovered(iSource<?> source, List<iUniStorage<?>> handles) {
        var node = perSource.get(source);
        if (node == null) {
            if (handles.isEmpty()) return;
            node = register(source);
            node.automatic = true;
        }
        var iterator = node.handles.iterator();
        while (iterator.hasNext()) {
            var handle = iterator.next();
            if (handle.supplied() || handles.contains(handle.storage())) continue;
            iterator.remove();
            afterRemove(source, handle.storage());
        }
        for (var storage : handles) {
            if (node.add(storage, false)) afterAdd(source, storage);
        }
        if (node.automatic && node.handles.isEmpty() && node.faces.isEmpty()) onRemoved(source, null);
    }

    private void releaseStorage(iSource<?> source, Node node) {
        var previous = List.copyOf(node.handles);
        node.handles.clear();
        for (var handle : previous) afterRemove(source, handle.storage());
    }

    @Override
    public void onRemoved(iSource<?> source, @Nullable iUniStorage<?> storage) {
        var node = perSource.get(source);
        if (node == null) return;
        if (storage != null) {
            if (!node.handles.removeIf(handle -> handle.storage().equals(storage))) return;
            afterRemove(source, storage);
            if (!node.handles.isEmpty()) return;
        } else {
            releaseStorage(source, node);
        }

        perSource.remove(source);
        afterRemove(source);
        if (node.chunk != null) detach(node.chunk, source);
    }

    static boolean isWire(BlockState state) {
        return state.getBlock() instanceof WireBlock || state.is(UwuModCommon.WireBlocks);
    }

    @Override
    public void onBlockChanged(BlockSource source, BlockState oldState, BlockState newState) {
        if (oldState.getBlock() != newState.getBlock()) onRemoved(source, null);
        if (isWire(newState)) {
            var node = register(source);
            node.automatic = true;
            node.faces = MultifaceBlock.availableFaces(newState);
            discover(source);
        } else if (newState.hasBlockEntity()) {
            refreshStorage(source);
        }
    }

    @Override
    public void onNeighbourChanged(BlockSource source, BlockSource neighbour, boolean movedByPiston) {
        if (contacts(source, neighbour)) refreshNeighbour(neighbour);
    }

    boolean contacts(BlockSource wire, BlockSource endpoint) {
        var node = perSource.get(wire);
        if (node == null || manager.loadedState(wire.get()) == null) return false;
        var offset = endpoint.get().subtract(wire.get());
        if (offset.distManhattan(BlockPos.ZERO) != 1) return false;
        return node.faces.stream().anyMatch(face -> !face.getOpposite().getNormal().equals(offset));
    }

    Set<Direction> faces(BlockSource source) {
        var node = perSource.get(source);
        return node == null ? Set.of() : node.faces;
    }

    boolean hasWires() {
        return perSource.values().stream().anyMatch(node -> !node.faces.isEmpty());
    }

    Set<iSource<?>> inChunk(ChunkSource chunk) {
        return Set.copyOf(sourcesByChunk.get(chunk));
    }

    // Only the loaded part is being reconciled. Dormant sources stay indexed until their chunk returns.
    void reconcile(Map<BlockSource, Set<Direction>> wires, Set<BlockSource> endpoints) {
        for (var source : List.copyOf(perSource.keySet())) {
            if (!(source instanceof BlockSource block) || wires.containsKey(block)) continue;
            var node = perSource.get(block);
            if (manager.loadedState(block.get()) == null) continue;
            if (!node.faces.isEmpty() || (node.automatic && !endpoints.contains(block)))
                onRemoved(block, null);
        }
        wires.forEach((source, faces) -> {
            var node = register(source);
            node.faces = faces;
            node.legacyBlock = false;
            node.automatic = true;
        });
        for (var endpoint : endpoints) {
            var node = perSource.get(endpoint);
            if (node != null && node.legacyBlock) {
                node.legacyBlock = false;
                node.automatic = true;
            }
            if (node == null || node.handles.stream().noneMatch(handle -> !handle.supplied()))
                refreshStorage(endpoint);
        }
    }

    private void refreshNeighbour(BlockSource neighbour) {
        var state = manager.loadedState(neighbour.get());
        if (state == null || isWire(state)) return;
        if (state.hasBlockEntity()) {
            refreshStorage(neighbour);
        } else {
            replaceDiscovered(neighbour, List.of());
        }
    }

    // Restoring known nodes must not expand the network or inspect neighbouring chunks.
    private void restoreStorage(iSource<?> source) {
        if (source instanceof BlockSource block) {
            var state = manager.loadedState(block.get());
            if (state != null && state.hasBlockEntity() && !isWire(state)) refreshStorage(block);
        } else {
            discover(source);
        }
    }

    @Override
    public void onLoad(ChunkSource chunk) {
        for (var source : List.copyOf(sourcesByChunk.get(chunk))) restoreStorage(source);
    }

    @Override
    public void onUnload(ChunkSource chunk) {
        // Keep topology and chunk indexing; only active storage handles are chunk-scoped.
        for (var source : sourcesByChunk.get(chunk))
            releaseStorage(source, perSource.get(source));
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        id.saveAdditional(tag, registries);
        var nodes = new ListTag();
        for (var source : perSource.keySet()) {
            var node = new CompoundTag();
            source.saveAdditional(node, registries);
            var member = perSource.get(source);
            if (!member.legacyBlock) node.putBoolean("automatic", member.automatic);
            node.putByte("faces", (byte) member.faces.stream().mapToInt(face -> 1 << face.ordinal()).sum());
            nodes.add(node);
        }
        tag.put("nodes", nodes);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        for (var source : List.copyOf(perSource.keySet())) onRemoved(source, null);
        id.loadAdditional(tag, registries);
        for (var node : tag.getList("nodes", Tag.TAG_COMPOUND)) {
            var source = iSource.load((CompoundTag) node, registries, server);
            if (source == null) continue;
            var member = register(source);
            var data = (CompoundTag) node;
            // Legacy saves did not distinguish discovered block nodes from explicit ones.
            member.legacyBlock = source instanceof BlockSource && !data.contains("automatic");
            member.automatic = data.getBoolean("automatic");
            int mask = data.getByte("faces");
            if (mask != 0) {
                member.faces = EnumSet.noneOf(Direction.class);
                for (var face : Direction.values())
                    if ((mask & (1 << face.ordinal())) != 0) member.faces.add(face);
            }
            restoreStorage(source);
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        loadAdditional(tag, registries, manager.server());
    }
}
