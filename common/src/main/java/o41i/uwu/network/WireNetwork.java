package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimaps;
import com.google.common.collect.SetMultimap;
import com.google.common.collect.Sets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.saveddata.SavedData;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.source.*;
import o41i.uwu.network.WireRoutes.Cell;
import o41i.uwu.wire.WireBlock;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * One saved network per name and dimension. Membership survives chunk unloads.
 */
public class WireNetwork extends SavedData implements iNetwork {
    private final ServerLevel level;
    private final WireNetworkManager manager;
    private final SetMultimap<ChunkPos, BlockPos> positions = HashMultimap.create();
    // Explicit membership also covers chunks containing only a run of wire.
    private final Set<ChunkPos> registered = new HashSet<>();
    private final Set<ChunkSource> chunks = new HashSet<>();
    private final SetMultimap<ItemStackSource, iUniStorage<?>> items = HashMultimap.create();
    private final SetMultimap<EntitySource<?>, iUniStorage<?>> entities = HashMultimap.create();
    private final SetMultimap<BlockSource, iUniStorage<?>> nodes = HashMultimap.create();
    private final SetMultimap<iUniStorage<?>, iUniStorage<?>> connections = HashMultimap.create();

    public static WireNetwork get(ServerLevel level, String name) {
        if (!name.matches("[a-z0-9_-]+")) throw new IllegalArgumentException("Invalid network name: " + name);
        var manager = WireNetworkManager.get(level.getServer());
        var factory = new Factory<>(() -> new WireNetwork(level, manager),
                (tag, registries) -> load(level, manager, tag), DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        return level.getDataStorage().computeIfAbsent(factory, "uwu_wire_" + name);
    }

    WireNetwork(ServerLevel level, WireNetworkManager manager) {
        this.level = level;
        this.manager = manager;
    }

    static WireNetwork load(ServerLevel level, WireNetworkManager manager, CompoundTag tag) {
        var network = new WireNetwork(level, manager);
        for (long packed : tag.getLongArray("Chunks")) {
            network.registered.add(new ChunkPos(packed));
        }
        for (long packed : tag.getLongArray("Nodes")) {
            var pos = BlockPos.of(packed);
            network.positions.put(new ChunkPos(pos), pos);
        }
        // Older saves only have Nodes. Include their chunks without requesting terrain.
        for (var pos : network.savedChunks()) {
            var chunk = new ChunkSource(level, pos);
            manager.remember(network, chunk);
            if (level != null && level.getChunkSource().getChunkNow(pos.x, pos.z) != null) {
                // There are no live handles to route until the caller registers them.
                network.chunks.add(chunk);
                manager.chunk(network, chunk, true);
            }
        }
        return network;
    }

    @Override
    public @NotNull CompoundTag save(CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        tag.putLongArray("Chunks", registered.stream().mapToLong(ChunkPos::toLong).toArray());
        tag.putLongArray("Nodes", positions.values().stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    /** All member chunks, including unloaded chunks and chunks inferred from saved endpoints. */
    public Set<ChunkPos> savedChunks() {
        return Sets.union(registered, positions.keySet());
    }

    /**
     * Saved positions whose live storage handles can be supplied again on chunk load.
     */
    public Set<BlockPos> positions(ChunkPos chunk) {
        return Set.copyOf(positions.get(chunk));
    }

    @Override
    public Set<ChunkSource> chunks() {
        return Collections.unmodifiableSet(chunks);
    }

    @Override
    public SetMultimap<ItemStackSource, iUniStorage<?>> items() {
        return Multimaps.unmodifiableSetMultimap(items);
    }

    @Override
    public SetMultimap<EntitySource<?>, iUniStorage<?>> entities() {
        return Multimaps.unmodifiableSetMultimap(entities);
    }

    @Override
    public SetMultimap<BlockSource, iUniStorage<?>> nodes() {
        return Multimaps.unmodifiableSetMultimap(nodes);
    }

    @Override
    public SetMultimap<iUniStorage<?>, iUniStorage<?>> connections() {
        return Multimaps.unmodifiableSetMultimap(connections);
    }

    private SetMultimap<?, iUniStorage<?>> endpoints(iSource<?> source) {
        return switch (source) {
            case ItemStackSource stack -> items;
            case EntitySource<?> entity -> entities;
            case BlockSource block -> nodes;
            default -> throw new IllegalArgumentException("Unsupported endpoint: " + source);
        };
    }

    @Override
    public boolean is(iSource<?> source) {
        return source instanceof ChunkSource chunk ? chunks.contains(chunk) : endpoints(source).containsKey(source);
    }

    @Override
    public boolean add(iSource<?> source, iUniStorage<?>... storages) {
        if (source instanceof ChunkSource chunk) {
            if (storages.length != 0 || chunk.owner().level() != level) return false;
            var pos = chunk.owner().pos();
            boolean added = registered.add(pos);
            if (added) {
                manager.remember(this, chunk);
                setDirty();
            }
            if (level != null && level.getChunkSource().getChunkNow(pos.x, pos.z) == null) return added;
            return activate(chunk) || added;
        }
        if (source instanceof BlockSource(BlockSource.ExactBlockPos owner1) && owner1.level() != level) return false;
        if (source instanceof EntitySource<?> entity && (entity.owner().isRemoved() || entity.owner().level() != level)) {
            return false;
        }

        boolean changed = false;
        for (var storage : List.of(storages)) {
            boolean added = switch (source) {
                case ItemStackSource stack -> items.put(stack, storage);
                case EntitySource<?> entity -> entities.put(entity, storage);
                case BlockSource block -> nodes.put(block, storage);
                default -> false;
            };
            if (added) {
                manager.endpoint(this, source, storage, true);
                changed = true;
            }
        }
        if (!changed) return false;
        if (source instanceof BlockSource(BlockSource.ExactBlockPos owner)) {
            var pos = owner.pos();
            if (positions.put(new ChunkPos(pos), pos)) {
                manager.remember(this, new ChunkSource(level, pos));
                setDirty();
            }
        }
        if (!(source instanceof ItemStackSource)) recalculate();
        return true;
    }

    boolean activate(ChunkSource chunk) {
        if (!chunks.add(chunk)) return false;
        manager.chunk(this, chunk, true);
        recalculate();
        return true;
    }

    /** Permanently delete this chunk's membership and endpoints. Normal unload uses remove(chunk). */
    public boolean forgetChunk(ChunkSource chunk) {
        if (chunk.owner().level() != level) return false;
        boolean changed = remove(chunk);
        var pos = chunk.owner().pos();
        boolean removed = registered.remove(pos);
        removed |= !positions.removeAll(pos).isEmpty();
        if (removed) {
            manager.forget(this, chunk);
            setDirty();
        }
        return changed || removed;
    }

    @Override
    public boolean update(iSource<?> source) {
        if (source instanceof EntitySource<?> entity && (entity.owner().isRemoved() || entity.owner().level() != level)) {
            return remove(entity);
        }
        if (source instanceof BlockSource(BlockSource.ExactBlockPos owner)) {
            if (owner.level() != level) return false;
        } else if (!is(source)) {
            return false;
        }
        return recalculate();
    }

    @Override
    public boolean remove(iSource<?> source, iUniStorage<?> storage) {
        if (source instanceof ChunkSource || !endpoints(source).remove(source, storage)) return false;
        manager.endpoint(this, source, storage, false);
        if (source instanceof BlockSource block && !nodes.containsKey(block)) forget(block);
        if (!(source instanceof ItemStackSource)) recalculate();
        return true;
    }

    @Override
    public boolean remove(iSource<?> source) {
        if (source instanceof ChunkSource chunk) {
            if (chunk.owner().level() != level) return false;
            boolean changed = chunks.remove(chunk);
            if (changed) manager.chunk(this, chunk, false);
            // Endpoints can register before the chunk reaches FULL.
            for (var pos : positions.get(chunk.owner().pos())) changed |= detach(new BlockSource(level, pos));
            for (var entity : Set.copyOf(entities.keySet())) {
                if (entity.owner().chunkPosition().equals(chunk.owner().pos())) changed |= detach(entity);
            }
            if (!changed) return false;
        } else {
            boolean changed = detach(source);
            if (source instanceof BlockSource block) changed |= forget(block);
            if (!changed) return false;
        }
        if (!(source instanceof ItemStackSource)) recalculate();
        return true;
    }

    private boolean detach(iSource<?> source) {
        var removed = endpoints(source).removeAll(source);
        for (var storage : removed) manager.endpoint(this, source, storage, false);
        return !removed.isEmpty();
    }

    private boolean forget(BlockSource block) {
        var pos = block.owner().pos();
        var chunk = new ChunkPos(pos);
        if (block.owner().level() != level || !positions.remove(chunk, pos)) return false;
        if (!savedChunks().contains(chunk)) {
            var source = new ChunkSource(level, chunk);
            manager.forget(this, source);
            if (chunks.remove(source)) manager.chunk(this, source, false);
        }
        setDirty();
        return true;
    }

    Cell read(BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return Cell.CLOSED;
        var state = chunk.getBlockState(pos);
        if (state.getBlock() instanceof WireBlock) return new Cell(false, MultifaceBlock.availableFaces(state));
        return state.isAir() ? Cell.AIR : Cell.CLOSED;
    }

    private boolean recalculate() {
        var endpoints = HashMultimap.<BlockPos, iUniStorage<?>>create();
        nodes.asMap().forEach((block, storages) -> attach(endpoints, block.owner().pos(), storages));
        entities.asMap().forEach((source, storages) -> {
            var entity = source.owner();
            if (!entity.isRemoved() && entity.level() == level) attach(endpoints, entity.blockPosition(), storages);
        });

        var result = HashMultimap.<iUniStorage<?>, iUniStorage<?>>create();
        new WireRoutes(pos -> chunks.contains(new ChunkSource(level, pos)) ? read(pos) : Cell.CLOSED)
                .connect(endpoints, result);
        if (connections.equals(result)) return false;
        connections.forEach((from, to) -> {
            if (!result.containsEntry(from, to)) manager.connection(from, to, false);
        });
        result.forEach((from, to) -> {
            if (!connections.containsEntry(from, to)) manager.connection(from, to, true);
        });
        connections.clear();
        connections.putAll(result);
        return true;
    }

    private void attach(SetMultimap<BlockPos, iUniStorage<?>> endpoints, BlockPos pos,
                        Collection<iUniStorage<?>> storages) {
        if (!chunks.contains(new ChunkSource(level, pos))) return;
        if (level != null && level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return;
        endpoints.putAll(pos, storages);
    }
}
