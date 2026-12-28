package o41i.uwu.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.UwuModCommon;

import java.util.Set;
import java.util.function.Function;

/**
 * Surface connectivity rules shared by placement, routing, rendering, and storage discovery.
 *
 * <p>A wire is represented by block-local faces rather than 3D volume.  These helpers answer
 * whether two tracks meet locally, across a straight edge, or around a convex outside corner.</p>
 */
public final class WireGeometry {
    private WireGeometry() {}

    /**
     * The four ways a track ending in {@code along} can continue.
     * NONE means no connection; INSIDE stays on the current face, STRAIGHT crosses into an
     * adjacent block, and OUTSIDE wraps around a convex bend.
     */
    public enum Edge { NONE, INSIDE, STRAIGHT, OUTSIDE }

    public record Cell(boolean air, Set<Direction> faces) {
        public static final Cell AIR = new Cell(true, Set.of());
        public static final Cell CLOSED = new Cell(false, Set.of());

        public static Cell of(BlockState state) {
            if (state == null) return CLOSED;
            if (state.isAir()) return AIR;
            return isWire(state) ? new Cell(false, MultifaceBlock.availableFaces(state)) : CLOSED;
        }
    }

    public static boolean isWire(BlockState state) {
        return state.getBlock() instanceof WireBlock || state.is(UwuModCommon.WireBlocks);
    }

    public static boolean contacts(Direction face, Direction side) {
        return side != face.getOpposite();
    }

    public static Edge edge(BlockPos pos, Direction face, Direction along, Function<BlockPos, Cell> read) {
        if (face.getAxis() == along.getAxis()) return Edge.NONE;
        if (read.apply(pos).faces().contains(along)) return Edge.INSIDE;
        var next = pos.relative(along);
        var adjacent = read.apply(next);
        if (adjacent.faces().contains(face)) return Edge.STRAIGHT;
        if (adjacent.air() && read.apply(next.relative(face)).faces().contains(along.getOpposite()))
            return Edge.OUTSIDE;
        return Edge.NONE;
    }
}
