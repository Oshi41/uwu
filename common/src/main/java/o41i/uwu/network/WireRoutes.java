package o41i.uwu.network;

import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.iUniStorage;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One breadth-first search per connected group of wire faces. Create a fresh instance
 * for each recalculation so cached block states and visited faces belong to one layout.
 * The result records reachable storage pairs without retaining individual paths.
 */
public final class WireRoutes {
    record Cell(boolean air, Set<Direction> faces) {
        static final Cell AIR = new Cell(true, Set.of());
        static final Cell CLOSED = new Cell(false, Set.of());
    }

    // Opposite faces can occupy the same block without touching. Position alone would merge them.
    public record Track(BlockPos pos, Direction face) {
        void contacts(Consumer<BlockPos> accept) {
            accept.accept(pos);
            for (var side : DIRECTIONS) {
                if (side != face.getOpposite()) accept.accept(pos.relative(side));
            }
        }
    }

    private static final Direction[] DIRECTIONS = Direction.values();
    private final Function<BlockPos, Cell> read;
    private final Map<BlockPos, Cell> cells = new HashMap<>();
    private final Set<Track> visited = new HashSet<>();
    private final Queue<Track> queue = new ArrayDeque<>();

    WireRoutes(Function<BlockPos, Cell> read) {
        this.read = read;
    }

    public static Set<BlockPos> connectedPositions(Level level, BlockPos start, Block wireBlock) {
        if (!level.hasChunkAt(start)) return Set.of();
        BlockState startState = level.getBlockState(start);
        if (startState.getBlock() != wireBlock) return Set.of();

        var routes = new WireRoutes(pos -> {
            if (!level.hasChunkAt(pos)) return Cell.CLOSED;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() == wireBlock)
                return new Cell(false, MultifaceBlock.availableFaces(state));
            return state.isAir() ? Cell.AIR : Cell.CLOSED;
        });
        var positions = new HashSet<BlockPos>();
        for (Direction face : MultifaceBlock.availableFaces(startState)) {
            routes.walk(new Track(start, face), track -> positions.add(track.pos()));
        }
        return Set.copyOf(positions);
    }

    public static Set<BlockPos> contactPositions(Level level, Set<BlockPos> network, Block wireBlock) {
        var contacts = new HashSet<BlockPos>();
        for (BlockPos pos : network) {
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() != wireBlock) continue;
            for (Direction face : MultifaceBlock.availableFaces(state))
                new Track(pos, face).contacts(contacts::add);
        }
        return Set.copyOf(contacts);
    }

    private Cell cell(BlockPos pos) {
        return cells.computeIfAbsent(pos, read);
    }

    private void visit(Track track) {
        if (visited.add(track)) queue.add(track);
    }

    boolean visited(Track track) {
        return visited.contains(track);
    }

    /** Placement and routing must agree about exactly which faces touch. */
    void walk(Track start, Consumer<Track> accept) {
        visit(start);
        while (!queue.isEmpty()) {
            var track = queue.remove();
            accept.accept(track);
            neighbours(track, this::visit);
        }
    }

    void neighbours(Track track, Consumer<Track> accept) {
        for (var side : DIRECTIONS) {
            if (side.getAxis() != track.face().getAxis()) follow(track, side, accept);
        }
    }

    void connect(Multimap<BlockPos, iUniStorage<?>> endpoints, Multimap<iUniStorage<?>, iUniStorage<?>> result) {
        // Start near endpoints. A disconnected run with no endpoints cannot contribute a pair.
        for (var pos : endpoints.keySet()) {
            start(pos, endpoints, result);
            for (var side : DIRECTIONS) start(pos.relative(side), endpoints, result);
        }
    }

    private void start(BlockPos pos, Multimap<BlockPos, iUniStorage<?>> endpoints,
                       Multimap<iUniStorage<?>, iUniStorage<?>> result) {
        for (var face : cell(pos).faces()) {
            var start = new Track(pos, face);
            if (visited.contains(start)) continue;
            Set<iUniStorage<?>> component = new HashSet<>();
            walk(start, track -> track.contacts(contact -> component.addAll(endpoints.get(contact))));
            // Emit both directions within this component only. Storages are terminals, so
            // touching two separate runs never lets the search jump from one to the other.
            for (var from : component) {
                for (var to : component) {
                    if (!from.equals(to)) result.put(from, to);
                }
            }
        }
    }

    /** Follow one edge using the same corner and obstruction rules as WireShape. */
    private void follow(Track track, Direction along, Consumer<Track> accept) {
        // An inside corner turns onto a perpendicular face within the same block.
        if (cell(track.pos()).faces().contains(along)) {
            accept.accept(new Track(track.pos(), along));
            return;
        }
        var next = track.pos().relative(along);
        var adjacent = cell(next);
        if (adjacent.faces().contains(track.face())) {
            accept.accept(new Track(next, track.face()));
        } else if (adjacent.air()) {
            // An outside corner crosses open space to the next face on the same support.
            var around = next.relative(track.face());
            if (cell(around).faces().contains(along.getOpposite()))
                accept.accept(new Track(around, along.getOpposite()));
        }
    }
}
