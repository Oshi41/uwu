package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import o41i.uwu.util.UwuUtils;
import o41i.uwu.wire.WireGeometry;
import o41i.uwu.wire.WireGeometry.Cell;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * One breadth-first search per connected group of wire faces. Create a fresh instance
 * for each recalculation so cached block states and visited faces belong to one layout.
 *
 * <p>The search key is a (block position, face) pair: one block can carry two tracks that
 * meet at a point in space but must not be considered electrically connected.</p>
 */
public final class WireRoutes {
    // Opposite faces can occupy the same block without touching. Position alone would merge them.
    public record Track(BlockPos pos, Direction face) {
        /**
         * Enumerates the local side of this track and every adjacent block in the route's
         * contact plane.  Opposite faces are kept distinct by the caller's Track key.
         */
        public void contacts(Consumer<BlockPos> accept) {
            accept.accept(pos);
            for (var side : DIRECTIONS) {
                if (WireGeometry.contacts(face, side)) accept.accept(pos.relative(side));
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
        var positions = new HashSet<BlockPos>();
        var routes = loaded(level, wireBlock);
        for (var face : routes.cell(start).faces()) {
            routes.walk(new Track(start, face), track -> positions.add(track.pos()));
        }
        return Set.copyOf(positions);
    }

    /** Visit just the component under the probe, even on a block with opposite faces. */
    public static void visitConnected(Level level, Block wireBlock, Track start, Consumer<Track> accept) {
        var routes = loaded(level, wireBlock);
        if (routes.cell(start.pos()).faces().contains(start.face()))
            routes.walk(start, ignored -> true, accept);
    }

    /**
     * Visit only the portion of a connected component within range. Tracks outside the radius
     * are neither accepted nor expanded, bounding work for client-side probe highlights.
     */
    public static void visitConnectedWithinRange(Level level, Block wireBlock, Track start, Vec3 center,
                                                 double range, Consumer<Track> accept) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(wireBlock, "wireBlock");
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(center, "center");
        Objects.requireNonNull(accept, "accept");
        if (!Double.isFinite(range) || range < 0)
            throw new IllegalArgumentException("range must be finite and not negative");
        double rangeSquared = range * range;
        var routes = loaded(level, wireBlock);
        if (routes.cell(start.pos()).faces().contains(start.face())) {
            routes.walk(start, track -> track.pos().getCenter().distanceToSqr(center) <= rangeSquared, accept);
        }
    }

    private static WireRoutes loaded(Level level, Block wireBlock) {
        return new WireRoutes(pos -> {
            if (!UwuUtils.isChunkLoaded(level, pos)) return Cell.CLOSED;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() == wireBlock)
                return new Cell(false, MultifaceBlock.availableFaces(state));
            return state.isAir() ? Cell.AIR : Cell.CLOSED;
        });
    }

    public static Set<BlockPos> contactPositions(Level level, Set<BlockPos> network, Block wireBlock) {
        var contacts = new HashSet<BlockPos>();
        for (BlockPos pos : network) {
            if (!UwuUtils.isChunkLoaded(level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() != wireBlock) continue;
            for (Direction face : MultifaceBlock.availableFaces(state))
                new Track(pos, face).contacts(contacts::add);
        }
        return Set.copyOf(contacts);
    }

    Cell cell(BlockPos pos) {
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
        walk(start, ignored -> true, accept);
    }

    private void walk(Track start, Predicate<Track> shouldExpand, Consumer<Track> accept) {
        visit(start);
        while (!queue.isEmpty()) {
            var track = queue.remove();
            if (!shouldExpand.test(track)) continue;
            accept.accept(track);
            neighbours(track, this::visit);
        }
    }

    void neighbours(Track track, Consumer<Track> accept) {
        for (var side : DIRECTIONS) {
            switch (WireGeometry.edge(track.pos(), track.face(), side, this::cell)) {
                case INSIDE -> accept.accept(new Track(track.pos(), side));
                case STRAIGHT -> accept.accept(new Track(track.pos().relative(side), track.face()));
                case OUTSIDE -> accept.accept(new Track(track.pos().relative(side).relative(track.face()), side.getOpposite()));
                case NONE -> { }
            }
        }
    }
}
