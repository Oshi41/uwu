package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.SetMultimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.network.iRoutes;
import o41i.uwu.api.network.iRoutes.Endpoint;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.source.EntitySource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.wire.iWireBlock;
import o41i.uwu.wire.WireGeometry;
import o41i.uwu.wire.WireGeometry.Cell;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Stream;

/**
 * Runtime membership model for one network.
 *
 * <p>Block and entity positions are kept as stable source identities, while storage adapters
 * are refreshed independently when chunks load or unload.  This lets a network retain its
 * topology through unloads without retaining stale inventory or block-state handles.</p>
 */
public abstract class Network implements iNetwork {
    private final iNetworkManager manager;
    private final NetworkKey id;
    private iRoutes cachedRoutes;
    private final Map<EntitySource<?>, BlockPos> entityPositions = new HashMap<>();
    private final Map<iSource<?>, Node> perSource = new HashMap<>();
    private final SetMultimap<ChunkSource, iSource<?>> sourcesByChunk = HashMultimap.create();

    @Override
    public void absorb(iNetwork other) {
        if (!beginChange())
            return;

        if (!(other instanceof Network sourceNetwork)) {
            UwuModCommon.LOG.warn("Only server network implementations can be merged");
            return;
        }


        for (var source : List.copyOf(sourceNetwork.perSource.keySet())) {
            var original = sourceNetwork.perSource.get(source);
            var prior = perSource.get(source);
            var target = register(source);
            if (prior == null) target.legacyBlock = original.legacyBlock;
            target.automatic = original.automatic && (prior == null || prior.automatic);
            if (!original.faces.isEmpty()) {
                var union = EnumSet.noneOf(Direction.class);
                union.addAll(target.faces);
                union.addAll(original.faces);
                target.faces = union;
            }
            original.resourceFaces.forEach((resource, faces) -> target.resourceFaces.merge(resource, faces, (a, b) -> {
                var union = EnumSet.noneOf(Direction.class);
                union.addAll(a);
                union.addAll(b);
                return union;
            }));
            for (var handle : original.handles) {
                // Shared inventories can have a different adapter for the same resource in each network.
                if (!handle.supplied() && target.handles.stream().anyMatch(existing ->
                        !existing.supplied() && existing.storage().resource().equals(handle.storage().resource())))
                    continue;
                if (target.add(handle.storage(), handle.supplied())) afterAdd(source, handle.storage());
            }
            sourceNetwork.onRemoved(source, null);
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

    @Override
    public int size() {
        return perSource.size();
    }

    @Override
    public iRoutes recalculateRoutes() {
        if (!beginChange()) return NetworkRoutes.empty(id);
        // Route endpoints are indexed by block position.  Sorting within a position makes
        // route iteration deterministic across HashMap and multimap implementations.
        var terminals = new TreeMap<BlockPos, List<Endpoint>>();
        for (var entry : perSource.entrySet()) {
            var source = entry.getKey();
            var node = entry.getValue();
            if (node.handles.isEmpty()) continue;
            BlockPos pos;
            if (source instanceof BlockSource block && block.get().level() == manager.level()) {
                pos = BlockPos.of(block.get().asLong());
            } else if (source instanceof EntitySource<?> entity) {
                pos = entityPosition(entity);
                entityPositions.put(entity, pos);
                if (pos == null) continue;
                register(entity);
            } else continue;
            if (manager.loadedState(pos) == null) continue;
            var endpoints = terminals.computeIfAbsent(pos, ignored -> new ArrayList<>());
            for (var handle : node.handles) endpoints.add(new Endpoint(source, handle.storage()));
        }
        // BlockPos uses Y, Z, X order. Handles tied on source and resource keep registration order.
        var order = Comparator.comparing((Endpoint endpoint) -> endpoint.storage().resource().id())
                .thenComparing(endpoint -> endpoint.source() instanceof EntitySource<?> entity
                        ? entity.get().getUUID() : null, Comparator.nullsFirst(Comparator.naturalOrder()));
        terminals.values().forEach(endpoints -> endpoints.sort(order));
        cachedRoutes = new NetworkRoutes(id, resource -> new WireRoutes(pos -> routeCell(pos, resource)), terminals);
        return cachedRoutes;
    }

    @Override
    public NetworkKey id() {
        return id;
    }


    private boolean onServerThread() {
        if (manager.isOwnerThread()) return true;
        UwuModCommon.LOG.error("Ignoring access to {} outside the server thread on {}", id.name(), Thread.currentThread().getName());
        return false;
    }

    private boolean beginChange() {
        if (!onServerThread()) return false;
        cachedRoutes = null;
        entityPositions.clear();
        return true;
    }

    @Override
    public void invalidateRoutes() {
        beginChange();
    }

    @Override
    public iRoutes routes() {
        if (!onServerThread()) return NetworkRoutes.empty(id);
        if (cachedRoutes == null) return recalculateRoutes();
        // Entities can move between callbacks, even within the same chunk.
        for (var entry : entityPositions.entrySet()) {
            if (!Objects.equals(entry.getValue(), entityPosition(entry.getKey()))) return recalculateRoutes();
        }
        return cachedRoutes;
    }

    @Nullable
    private BlockPos entityPosition(EntitySource<?> source) {
        var entity = source.get();
        if (entity == null || entity.isRemoved() || entity.level() != manager.level()) return null;
        return entity.blockPosition().immutable();
    }

    @Override
    public void onBlockChanged(BlockSource source, BlockState oldState, BlockState newState) {
        if (!beginChange()) return;
        // A block becoming or ceasing to be wire infrastructure requires removal of the whole
        // old member; topology rebuilding later discovers and attaches the replacement state.
        if (oldState.getBlock() != newState.getBlock()) onRemoved(source, null);
        if (iWireBlock.is(newState)) {
            var node = register(source);
            node.automatic = true;
            node.faces = MultifaceBlock.availableFaces(newState);
            discover(source);
        } else if (newState.hasBlockEntity()) {
            refreshStorage(source);
        }
    }

    private Cell routeCell(BlockPos pos, ResourceLocation resource) {
        var cell = manager.wireCell(pos, resource);
        if (cell.faces().isEmpty()) return cell;
        // A wire on the opposite face can belong to a different network at this same position.
        var owned = faces(new BlockSource(manager.level(), pos), resource);
        if (owned.isEmpty()) return Cell.CLOSED;
        if (owned.equals(cell.faces())) return cell;
        var active = EnumSet.copyOf(cell.faces());
        active.retainAll(owned);
        return new Cell(false, active);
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
        if (source instanceof ChunkSource && storage != null) {
            UwuModCommon.LOG.error("Ignoring storage registration on a chunk in {}", id.name());
            return;
        }
        if (!beginChange()) return;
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
            if (iWireBlock.is(state)) {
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
            invalidateRoutes();
            iterator.remove();
            afterRemove(source, handle.storage());
        }
        for (var storage : handles) {
            if (node.add(storage, false)) {
                invalidateRoutes();
                afterAdd(source, storage);
            }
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
        if (!beginChange()) return;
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

    @Override
    public Set<Direction> faces(BlockSource source, ResourceLocation resource) {
        var node = perSource.get(source);
        return node == null ? Set.of() : node.resourceFaces.getOrDefault(resource, Set.of());
    }

    @Override
    public void onNeighbourChanged(BlockSource source, BlockSource neighbour, boolean movedByPiston) {
        if (onServerThread() && contacts(source, neighbour)) refreshNeighbour(neighbour);
    }

    @Override
    public boolean contacts(BlockSource wire, BlockSource endpoint) {
        var node = perSource.get(wire);
        if (node == null || manager.loadedState(wire.get()) == null) return false;
        var offset = endpoint.get().subtract(wire.get());
        if (offset.distManhattan(BlockPos.ZERO) != 1) return false;
        var side = Direction.fromDelta(offset.getX(), offset.getY(), offset.getZ());
        return node.faces.stream().anyMatch(face -> WireGeometry.contacts(face, side));
    }

    @Override
    public Set<Direction> faces(BlockSource source) {
        var node = perSource.get(source);
        return node == null ? Set.of() : node.faces;
    }

    @Override
    public void reconcileResources(Map<ResourceLocation, Map<BlockSource, Set<Direction>>> wires, Set<BlockSource> endpoints) {
        if (!beginChange()) return;
        var combined = new HashMap<BlockSource, Set<Direction>>();
        wires.forEach((resource, members) -> members.forEach((source, faces) ->
                combined.computeIfAbsent(source, ignored -> EnumSet.noneOf(Direction.class)).addAll(faces)));
        for (var entry : perSource.entrySet()) {
            if (entry.getKey() instanceof BlockSource block && manager.loadedState(block.get()) != null)
                entry.getValue().resourceFaces.clear();
        }
        reconcile(combined, endpoints);
        wires.forEach((resource, members) -> members.forEach((source, faces) ->
                register(source).resourceFaces.put(resource, Set.copyOf(faces))));
    }

    @Override
    public boolean hasWires() {
        return perSource.values().stream().anyMatch(node -> !node.faces.isEmpty());
    }

    @Override
    public Set<iSource<?>> inChunk(ChunkSource chunk) {
        return Set.copyOf(sourcesByChunk.get(chunk));
    }

    // Only the loaded part is being reconciled. Dormant sources stay indexed until their chunk returns.
    @Override
    public void reconcile(Map<BlockSource, Set<Direction>> wires, Set<BlockSource> endpoints) {
        if (!beginChange()) return;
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
            var resources = new CompoundTag();
            member.resourceFaces.forEach((resource, faces) -> resources.putByte(resource.toString(), (byte) faces.stream().mapToInt(face -> 1 << face.ordinal()).sum()));
            node.put("resourceFaces", resources);
            nodes.add(node);
        }
        tag.put("nodes", nodes);
    }

    private void refreshNeighbour(BlockSource neighbour) {
        var state = manager.loadedState(neighbour.get());
        if (state == null || iWireBlock.is(state)) return;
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
            if (state != null && state.hasBlockEntity() && !iWireBlock.is(state)) refreshStorage(block);
        } else {
            discover(source);
        }
    }

    @Override
    public void onLoad(ChunkSource chunk) {
        if (!beginChange()) return;
        for (var source : List.copyOf(sourcesByChunk.get(chunk))) restoreStorage(source);
    }

    @Override
    public void onUnload(ChunkSource chunk) {
        if (!beginChange()) return;
        // Keep topology and chunk indexing; only active storage handles are chunk-scoped.
        for (var source : sourcesByChunk.get(chunk))
            releaseStorage(source, perSource.get(source));
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        if (!beginChange()) return;
        for (var source : List.copyOf(perSource.keySet())) onRemoved(source, null);
        id.loadAdditional(tag, registries);
        var legacyResource = tag.contains("resource") ? ResourceLocation.tryParse(tag.getString("resource")) : null;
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
            var resources = data.getCompound("resourceFaces");
            for (var name : resources.getAllKeys()) {
                var resource = ResourceLocation.tryParse(name);
                if (resource == null) continue;
                var faces = EnumSet.noneOf(Direction.class);
                int resourceMask = resources.getByte(name);
                for (var face : Direction.values()) if ((resourceMask & (1 << face.ordinal())) != 0) faces.add(face);
                member.resourceFaces.put(resource, faces);
            }
            if (legacyResource != null && !member.faces.isEmpty() && !data.contains("resourceFaces"))
                member.resourceFaces.put(legacyResource, Set.copyOf(member.faces));
            restoreStorage(source);
        }
    }

    private static final class Node {
        // A node can have both a manually registered handle and discovered handles for the
        // same storage; the latter are replaced as the live adapter changes.
        private ChunkSource chunk;
        // True when this node was discovered from world topology rather than explicitly registered.
        private boolean automatic;
        private boolean legacyBlock;
        private Set<Direction> faces = Set.of();
        private final Map<ResourceLocation, Set<Direction>> resourceFaces = new HashMap<>();
        private final Set<Handle> handles = new LinkedHashSet<>();

        private boolean add(iUniStorage<?> storage, boolean supplied) {
            if (handles.contains(new Handle(storage, true))) return false;
            if (!handles.add(new Handle(storage, supplied))) return false;
            // Promoting a discovered handle to manual ownership keeps the same live handle.
            return !supplied || !handles.remove(new Handle(storage, false));
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        loadAdditional(tag, registries, manager.server());
    }
}
