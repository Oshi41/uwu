package o41i.uwu.network;

import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import o41i.uwu.api.iUniStorage;

import java.util.*;
import java.util.function.Function;

/** Flood each surface component once. A storage touching several components never bridges them. */
final class WireRoutes {
    record Cell(boolean air, Set<Direction> faces) {
        static final Cell AIR = new Cell(true, Set.of());
        static final Cell CLOSED = new Cell(false, Set.of());
    }

    private record Track(BlockPos pos, Direction face) {}

    private static final Direction[] DIRECTIONS = Direction.values();
    private final Function<BlockPos, Cell> read;
    private final Map<BlockPos, Cell> cells = new HashMap<>();
    private final Set<Track> visited = new HashSet<>();
    private final Queue<Track> queue = new ArrayDeque<>();

    WireRoutes(Function<BlockPos, Cell> read) {
        this.read = read;
    }

    private Cell cell(BlockPos pos) {
        return cells.computeIfAbsent(pos, read);
    }

    private void visit(BlockPos pos, Direction face) {
        var track = new Track(pos, face);
        if (visited.add(track)) queue.add(track);
    }

    void connect(Multimap<BlockPos, iUniStorage<?>> endpoints, Multimap<iUniStorage<?>, iUniStorage<?>> result) {
        for (var pos : endpoints.keySet()) {
            start(pos, endpoints, result);
            for (var side : DIRECTIONS) start(pos.relative(side), endpoints, result);
        }
    }

    private void start(BlockPos pos, Multimap<BlockPos, iUniStorage<?>> endpoints,
                       Multimap<iUniStorage<?>, iUniStorage<?>> result) {
        for (var face : cell(pos).faces()) {
            visit(pos, face);
            if (queue.isEmpty()) continue;
            Set<iUniStorage<?>> component = new HashSet<>();
            while (!queue.isEmpty()) {
                var track = queue.remove();
                component.addAll(endpoints.get(track.pos()));
                for (var side : DIRECTIONS) {
                    if (side != track.face().getOpposite()) {
                        component.addAll(endpoints.get(track.pos().relative(side)));
                    }
                    if (side.getAxis() != track.face().getAxis()) follow(track, side);
                }
            }
            for (var from : component) {
                for (var to : component) {
                    if (!from.equals(to)) result.put(from, to);
                }
            }
        }
    }

    // Match WireShape's inside corners, coplanar runs and exposed outside corners.
    private void follow(Track track, Direction along) {
        if (cell(track.pos()).faces().contains(along)) {
            visit(track.pos(), along);
            return;
        }
        var next = track.pos().relative(along);
        var adjacent = cell(next);
        if (adjacent.faces().contains(track.face())) {
            visit(next, track.face());
        } else if (adjacent.air()) {
            var around = next.relative(track.face());
            if (cell(around).faces().contains(along.getOpposite())) visit(around, along.getOpposite());
        }
    }
}
