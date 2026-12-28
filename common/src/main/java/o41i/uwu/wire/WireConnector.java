package o41i.uwu.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.wire.iWireBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A visible terminal between a wire track and one adjacent storage endpoint.
 *
 * <p>Only one wire-owned connector is emitted when several neighbouring wire blocks can
 * contact the same inventory; the position tie-break avoids duplicate but competing meshes.</p>
 */
public record WireConnector(BlockPos endpoint, Direction face, Direction direction) {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final double DEPTH = 2.0 / 16;
    private static final double WIDTH = 4.0 / 16;
    private static final Map<Geometry, WireShape> SHAPES = new ConcurrentHashMap<>();

    public static List<WireConnector> attached(Level level, BlockPos wirePos, BlockState wireState) {
        var connectors = new ArrayList<WireConnector>();
        for (Direction direction : DIRECTIONS) {
            BlockPos endpoint = wirePos.relative(direction);
            BlockEntity blockEntity = level.getBlockEntity(endpoint);
            if (blockEntity == null || iWireBlock.is(blockEntity)) continue;

            Direction face = contactFace(wireState, direction);
            if (face == null || !ownsEndpoint(level, wirePos, endpoint, wireState.getBlock())) continue;
            if (UwuModCommon.wireStorages(new BlockSource(level, endpoint)).findAny().isEmpty()) continue;
            connectors.add(new WireConnector(endpoint.immutable(), face, direction));
        }
        return List.copyOf(connectors);
    }

    public WireShape shape() {
        return SHAPES.computeIfAbsent(new Geometry(face, direction), Geometry::build);
    }

    private static WireShape build(Geometry geometry) {
        Direction face = geometry.face();
        Direction direction = geometry.direction();
        double[] size = {WIDTH, WIDTH, WIDTH};
        size[axisIndex(direction)] = DEPTH;
        if (face.getAxis() != direction.getAxis()) size[axisIndex(face)] = DEPTH;

        double[] center = {0.5, 0.5, 0.5};
        offsetToEdge(center, direction, size[axisIndex(direction)]);
        if (face.getAxis() != direction.getAxis())
            offsetToEdge(center, face, size[axisIndex(face)]);

        var midpoint = new Vec3(center[0], center[1], center[2]);
        var box = AABB.ofSize(midpoint, size[0], size[1], size[2]);
        return new WireShape(face, Shapes.create(box), Shapes.empty());
    }

    private record Geometry(Direction face, Direction direction) {
        WireShape build() {
            return WireConnector.build(this);
        }
    }

    private static void offsetToEdge(double[] center, Direction direction, double extent) {
        center[axisIndex(direction)] += direction.getAxisDirection().getStep() * (0.5 - extent / 2);
    }

    private static int axisIndex(Direction direction) {
        return switch (direction.getAxis()) {
            case X -> 0;
            case Y -> 1;
            case Z -> 2;
        };
    }

    private static boolean ownsEndpoint(Level level, BlockPos wirePos, BlockPos endpoint, Block wireBlock) {
        for (Direction direction : DIRECTIONS) {
            BlockPos otherPos = endpoint.relative(direction);
            if (otherPos.equals(wirePos)) continue;
            var otherWire = level.getBlockEntity(otherPos);
            if (!iWireBlock.is(otherWire) || otherWire.getBlockState().getBlock() != wireBlock) continue;
            if (contactFace(otherWire.getBlockState(), direction.getOpposite()) != null
                    && otherPos.compareTo(wirePos) < 0) return false;
        }
        return true;
    }

    private static Direction contactFace(BlockState state, Direction direction) {
        Direction normal = null;
        for (Direction face : MultifaceBlock.availableFaces(state)) {
            if (!WireGeometry.contacts(face, direction)) continue;
            if (direction.getAxis() != face.getAxis()) return face;
            if (direction == face) normal = face;
        }
        return normal;
    }
}
