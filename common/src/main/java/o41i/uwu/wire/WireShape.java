package o41i.uwu.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.wire.WireGeometry.Cell;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * The baked geometry for one surface track.
 *
 * <p>Lengths are in block units, and layout identity contains only face and end classifications.
 * Consequently identical layouts share a cached instance across all world positions.</p>
 */
public record WireShape(Direction face, VoxelShape body, VoxelShape stripe) {
    private static final double HEIGHT = 1.0 / 16;
    private static final double HALF_WIDTH = 1.5 / 16;
    private static final double STRIPE_HEIGHT = 1.0625 / 16;
    private static final double STRIPE_HALF_WIDTH = 0.75 / 16;

    // Bounded by six faces with four three-way ends each. No world references in the cache.
    private static final Map<Layout, WireShape> SHAPES = new ConcurrentHashMap<>();

    private enum End { STOP, EDGE, CONNECTOR, WRAP }

    public static WireShape at(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return at(state, level, pos, face, Set.of());
    }

    public static WireShape at(BlockState state, BlockGetter level, BlockPos pos, Direction face,
                               Set<Direction> connectorDirections) {
        Direction u = firstTangent(face);
        Direction v = u.getClockWise(face.getAxis());
        var origin = Cell.of(state);
        Function<BlockPos, Cell> read = target -> target == pos ? origin : neighbor(level, target);
        Layout layout = new Layout(face,
                end(pos, face, u, read, connectorDirections),
                end(pos, face, u.getOpposite(), read, connectorDirections),
                end(pos, face, v, read, connectorDirections),
                end(pos, face, v.getOpposite(), read, connectorDirections));
        return SHAPES.computeIfAbsent(layout, Layout::build);
    }

    private static Direction firstTangent(Direction face) {
        return face.getAxis() == Direction.Axis.X ? Direction.UP : Direction.EAST;
    }

    private static End end(BlockPos pos, Direction face, Direction along,
                           Function<BlockPos, Cell> read, Set<Direction> connectorDirections) {
        var edge = WireGeometry.edge(pos, face, along, read);
        if (edge != WireGeometry.Edge.INSIDE && connectorDirections.contains(along)) return End.CONNECTOR;
        return switch (edge) {
            case INSIDE, STRAIGHT -> End.EDGE;
            case NONE -> End.STOP;
            // Only one side owns the strip beyond the edge of a convex bend.
            case OUTSIDE -> face.getAxis().compareTo(along.getAxis()) < 0 ? End.WRAP : End.EDGE;
        };
    }

    private static Cell neighbor(BlockGetter level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            var chunk = server.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
            return chunk == null ? Cell.CLOSED : Cell.of(chunk.getBlockState(pos));
        }
        return Cell.of(level.getBlockState(pos));
    }

    private record Layout(Direction face, End forward, End back, End right, End left) {
        WireShape build() {
            return new WireShape(face, layer(HALF_WIDTH, HEIGHT), layer(STRIPE_HALF_WIDTH, STRIPE_HEIGHT));
        }

        private VoxelShape layer(double radius, double height) {
            Direction u = firstTangent(face);
            Direction v = u.getClockWise(face.getAxis());
            Vec3 midpoint = new Vec3(0.5, 0.5, 0.5).relative(face, (1 - height) / 2);
            double width = 2 * radius;
            AABB center = switch (face.getAxis()) {
                case X -> AABB.ofSize(midpoint, height, width, width);
                case Y -> AABB.ofSize(midpoint, width, height, width);
                case Z -> AABB.ofSize(midpoint, width, width, height);
            };

            VoxelShape first = span(center, u, forward, back, radius, height);
            if (right == End.STOP && left == End.STOP) return first;
            VoxelShape second = span(center, v, right, left, radius, height);
            return forward == End.STOP && back == End.STOP ? second : Shapes.or(first, second);
        }

        private static VoxelShape span(AABB center, Direction axis, End positive, End negative,
                                       double radius, double height) {
            AABB arm = extend(center, axis, positive, radius, height);
            return Shapes.create(extend(arm, axis.getOpposite(), negative, radius, height));
        }

        private static AABB extend(AABB box, Direction direction, End end, double radius, double height) {
            if (end == End.STOP) return box;
            double length = 0.5 - radius + (end == End.WRAP ? height : 0);
            return box.expandTowards(direction.getStepX() * length, direction.getStepY() * length,
                    direction.getStepZ() * length);
        }
    }
}
