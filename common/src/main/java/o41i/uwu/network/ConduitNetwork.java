package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.ConduitAdapter;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.api.transfer.iTransferRule;

import java.util.*;
import java.util.stream.Stream;

/** One instance per server level and compatible conduit type. */
public final class ConduitNetwork<T> implements iNetwork<T> {
    private final ServerLevel level;
    private final ConduitAdapter<T> adapter;
    private final WireGraph graph = new WireGraph();
    private final Map<ChunkPos, Set<BlockPos>> indexed = new HashMap<>();
    private final Map<BlockPos, iUniStorage<T>> nodes = new HashMap<>();
    private final Map<iUniStorage<T>, BlockPos> positions = new IdentityHashMap<>();
    private final Map<iTransferRule<T>, Map<BlockPos, TransferWindow>> budgets = new WeakHashMap<>();
    private boolean processing;

    public ConduitNetwork(ServerLevel level, ConduitAdapter<T> adapter) {
        this.level = Objects.requireNonNull(level);
        this.adapter = Objects.requireNonNull(adapter);
        ((NetworkEvents.Owner) level).uwu$networkEvents().register(level, this);
    }

    private LevelChunk loadedChunk(BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private boolean loaded(BlockPos pos) {
        return loadedChunk(pos) != null;
    }

    @Override
    public void onChunkStateChanged(Level world, ChunkPos pos, boolean isLoaded) {
        if (world != level) return;
        var previous = indexed.remove(pos);
        if (previous != null) previous.forEach(this::forget);
        if (!isLoaded) return;

        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) return;
        indexed.put(pos, new HashSet<>());
        for (BlockPos wire : adapter.wires(chunk)) onNodeChanged(wire);
        // A newly loaded chunk may contain only inventories beside existing wires.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var adjacent = new ChunkPos(pos.x + side.getStepX(), pos.z + side.getStepZ());
            for (BlockPos wire : indexed.getOrDefault(adjacent, Set.of())) {
                BlockPos neighbor = wire.relative(side.getOpposite());
                if (graph.isWire(wire) && pos.equals(new ChunkPos(neighbor))) refreshStorage(neighbor);
            }
        }
    }

    private void forget(BlockPos pos) {
        graph.set(pos, 0);
        var old = nodes.remove(pos);
        if (old != null) positions.remove(old);
    }

    private void refreshStorage(BlockPos pos) {
        if (graph.isWire(pos)) return;
        var entries = indexed.get(new ChunkPos(pos));
        if (entries == null) return;
        forget(pos);
        entries.remove(pos);
        if (!graph.touchesWire(pos)) return;
        LevelChunk chunk = loadedChunk(pos);
        if (chunk == null) return;
        var storage = adapter.storage(chunk, pos);
        if (storage != null) attach(pos, storage);
    }

    private void attach(BlockPos pos, iUniStorage<T> node) {
        indexed.get(new ChunkPos(pos)).add(pos);
        nodes.put(pos, node);
        positions.put(node, pos);
    }

    @Override
    public void associate(iUniStorage<T> node) {
        if (!(node.source().owner() instanceof BlockEntity owner) || owner.getLevel() != level) return;
        BlockPos pos = owner.getBlockPos().immutable();
        if (owner.isRemoved() || !loaded(pos) || !graph.touchesWire(pos) || graph.isWire(pos)) return;
        if (!indexed.containsKey(new ChunkPos(pos))) return;
        forget(pos);
        attach(pos, node);
    }

    @Override
    public void onNodeChanged(BlockPos position) {
        BlockPos pos = position.immutable();
        LevelChunk chunk = loadedChunk(pos);
        if (chunk == null) {
            onNodeRemoved(level, pos);
            return;
        }
        var entries = indexed.computeIfAbsent(new ChunkPos(pos), ignored -> new HashSet<>());
        long capacity = adapter.capacity(chunk, pos);
        if (capacity <= 0) {
            onNodeRemoved(level, pos);
            refreshStorage(pos);
            return;
        }
        if (nodes.containsKey(pos)) forget(pos);
        graph.set(pos, capacity);
        entries.add(pos);
        for (Direction side : Direction.values()) refreshStorage(pos.relative(side));
    }

    @Override
    public void onNodeRemoved(Level world, BlockPos pos) {
        if (world != level) return;
        var entries = indexed.get(new ChunkPos(pos));
        if (entries == null || !entries.remove(pos)) return;
        boolean wire = graph.isWire(pos);
        forget(pos);
        if (wire) {
            for (Direction side : Direction.values()) refreshStorage(pos.relative(side));
        }
    }

    private boolean active(BlockPos pos) {
        return pos != null && loaded(pos) && graph.touchesWire(pos);
    }

    @Override
    public Stream<iUniStorage<T>> allNodes() {
        return nodes.entrySet().stream().filter(e -> active(e.getKey())).map(Map.Entry::getValue).toList().stream();
    }

    @Override
    public Stream<iUniStorage<T>> connections(iUniStorage<T> from) {
        BlockPos start = positions.get(from);
        if (!active(start)) return Stream.empty();
        return allNodes().filter(to -> graph.connected(start, positions.get(to), this::loaded));
    }

    private record Result<T>(List<iUniStack<T>> transferred) implements iTransferResult<T> {
        @Override public boolean isSimulating() { return false; }
    }

    @Override
    public iTransferResult<T> process(iTransferRule<T> rule) {
        if (processing) throw new IllegalStateException("Recursive network transfer");
        processing = true;
        try {
            var moved = new ArrayList<iUniStack<T>>();
            var sources = rule.from(level, this).toList();
            var targets = rule.where(level, this).toList();
            for (var from : sources) {
                if (!active(positions.get(from))) continue;
                var stacks = rule.what(from).filter(s -> !s.isEmpty()).map(iUniStack::copy).toList();
                for (var stack : stacks) {
                    long left = stack.amount();
                    for (var to : targets) {
                        if (left <= 0 || !active(positions.get(from))) break;
                        if (from == to || !active(positions.get(to))) continue;
                        var result = transfer(rule, from, to, stacks, stack, left);
                        if (result == null) continue;
                        moved.add(result);
                        left -= result.amount();
                    }
                }
            }
            return new Result<>(List.copyOf(moved));
        } finally {
            processing = false;
        }
    }

    private iUniStack<T> transfer(iTransferRule<T> rule, iUniStorage<T> from, iUniStorage<T> to,
                                  List<iUniStack<T>> stacks, iUniStack<T> stack, long left) {
        var rate = rule.howFast(to, stacks);
        BlockPos start = positions.get(from);
        BlockPos end = positions.get(to);
        if (start == null || end == null) return null;

        long now = level.getGameTime();
        var windows = budgets.computeIfAbsent(rule, ignored -> new HashMap<>());
        var window = windows.computeIfAbsent(end, ignored -> new TransferWindow());
        long requested = Math.min(left, window.remaining(now, rate));
        if (requested <= 0) return null;

        var path = graph.route(start, end, now, this::loaded, requested);
        long limit = Math.min(requested, path.available());
        if (limit <= 0) return null;
        var result = adapter.move(from, to, stack, limit);
        if (result == null || result.isEmpty()) return null;
        if (result.amount() > limit) throw new IllegalStateException("Adapter exceeded transfer limit");

        window.charge(now, rate, result.amount());
        graph.charge(path, result.amount());
        return result;
    }
}
