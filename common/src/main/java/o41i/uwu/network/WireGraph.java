package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.*;
import java.util.function.Predicate;

/** Six-face adjacency is implicit. Only wires can be intermediate vertices. */
final class WireGraph {
    private final Map<BlockPos, Long> capacities = new HashMap<>();
    private final Map<BlockPos, Long> used = new HashMap<>();
    private long tick = Long.MIN_VALUE;
    private BlockPos remainingSource;
    private Map<BlockPos, Step> remainingRoutes;

    // Bound the number of cached search trees even in networks with many senders.
    private final Map<BlockPos, Map<BlockPos, Step>> routes = new LinkedHashMap<>(16, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<BlockPos, Map<BlockPos, Step>> eldest) {
            return size() > 16;
        }
    };

    void set(BlockPos pos, long capacity) {
        if (capacities.getOrDefault(pos, 0L) == capacity) return;
        if (capacity > 0) capacities.put(pos.immutable(), capacity);
        else capacities.remove(pos);
        routes.clear();
        remainingRoutes = null;
    }

    boolean isWire(BlockPos pos) {
        return capacities.containsKey(pos);
    }

    boolean touchesWire(BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (isWire(pos.relative(side))) return true;
        }
        return false;
    }

    private record Step(BlockPos wire, long width, Step previous) {}

    // Widest-path Dijkstra: a longer route can carry more than a short narrow one.
    private Map<BlockPos, Step> search(BlockPos source, boolean remaining, Predicate<BlockPos> loaded) {
        var best = new HashMap<BlockPos, Step>();
        var queue = new PriorityQueue<>(Comparator.comparingLong(Step::width).reversed());
        queue.add(new Step(source, Long.MAX_VALUE, null));
        while (!queue.isEmpty()) {
            Step current = queue.remove();
            if (current.previous != null && best.get(current.wire) != current) continue;
            for (Direction side : Direction.values()) {
                BlockPos next = current.wire.relative(side);
                long capacity = capacities.getOrDefault(next, 0L);
                if (remaining) capacity -= used.getOrDefault(next, 0L);
                long width = Math.min(current.width, capacity);
                Step old = best.get(next);
                if (width <= 0 || (old != null && old.width >= width) || !loaded.test(next)) continue;
                Step step = new Step(next, width, current);
                best.put(next, step);
                queue.add(step);
            }
        }
        return best;
    }

    private Step destination(Map<BlockPos, Step> tree, BlockPos to) {
        Step best = null;
        for (Direction side : Direction.values()) {
            Step step = tree.get(to.relative(side));
            if (step != null && (best == null || step.width > best.width)) best = step;
        }
        return best;
    }

    record Path(List<BlockPos> wires, long available) {}

    private Path path(Step step, Predicate<BlockPos> loaded) {
        if (step == null) return new Path(List.of(), 0);
        long available = step.width;
        var wires = new ArrayList<BlockPos>();
        while (step.previous != null) {
            if (!loaded.test(step.wire)) return new Path(List.of(), 0);
            wires.add(step.wire);
            available = Math.min(available, capacities.get(step.wire) - used.getOrDefault(step.wire, 0L));
            step = step.previous;
        }
        return new Path(wires, Math.max(0, available));
    }

    Path route(BlockPos from, BlockPos to, long now, Predicate<BlockPos> loaded, long requested) {
        if (tick != now) {
            used.clear();
            remainingRoutes = null;
            tick = now;
        }
        if (from.equals(to) || !loaded.test(from) || !loaded.test(to)) return new Path(List.of(), 0);
        var tree = routes.computeIfAbsent(from, pos -> search(pos, false, ignored -> true));
        Step end = destination(tree, to);
        Path path = path(end, loaded);
        if (end != null && path.available < Math.min(requested, end.width)) {
            // Reuse a failed search until the next transfer, topology change or tick.
            if (remainingRoutes == null || !from.equals(remainingSource)) {
                remainingRoutes = search(from, true, loaded);
                remainingSource = from;
            }
            return path(destination(remainingRoutes, to), loaded);
        }
        return path;
    }

    boolean connected(BlockPos from, BlockPos to, Predicate<BlockPos> loaded) {
        if (from.equals(to) || !loaded.test(from) || !loaded.test(to)) return false;
        var tree = routes.computeIfAbsent(from, pos -> search(pos, false, ignored -> true));
        Step end = destination(tree, to);
        for (Step s = end; s != null && s.previous != null; s = s.previous) {
            if (!loaded.test(s.wire)) return destination(search(from, false, loaded), to) != null;
        }
        return end != null;
    }

    void charge(Path path, long amount) {
        remainingRoutes = null;
        for (BlockPos wire : path.wires) used.merge(wire, amount, Long::sum);
    }
}

