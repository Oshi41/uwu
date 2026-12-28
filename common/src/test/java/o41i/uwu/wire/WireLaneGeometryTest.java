package o41i.uwu.wire;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WireLaneGeometryTest {
    private static boolean touches(AABB box, Direction direction) {
        return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? box.max(direction.getAxis()) == 1 : box.min(direction.getAxis()) == 0;
    }

    @Test
    void adjacentStraightArmsMeetForEveryFaceAndLane() {
        for (Direction face : Direction.values()) {
            for (WireShape.Lane lane : WireShape.Lane.values()) {
                var shape = new WireShape.Layout(face, lane, WireShape.End.EDGE, WireShape.End.EDGE,
                        WireShape.End.EDGE, WireShape.End.EDGE).build();
                for (Direction direction : Direction.values()) {
                    if (direction.getAxis() == face.getAxis()) continue;
                    for (var layer : new net.minecraft.world.phys.shapes.VoxelShape[]{shape.body(), shape.stripe()}) {
                        assertTrue(layer.toAabbs().stream().anyMatch(box -> touches(box, direction)),
                                face + " " + lane + " " + direction);
                    }
                }
            }
        }
    }

    @Test
    void straightLanesAreSeparateAndHaveMatchingCrossSections() {
        for (Direction face : Direction.values()) {
            var item = new WireShape.Layout(face, WireShape.Lane.ITEM, WireShape.End.EDGE, WireShape.End.EDGE,
                    WireShape.End.STOP, WireShape.End.STOP).build().body().bounds();
            var fluid = new WireShape.Layout(face, WireShape.Lane.FLUID, WireShape.End.EDGE, WireShape.End.EDGE,
                    WireShape.End.STOP, WireShape.End.STOP).build().body().bounds();
            assertFalse(item.intersects(fluid), face.toString());
            Direction axis = face.getAxis() == Direction.Axis.X ? Direction.UP : Direction.EAST;
            assertEquals(0, item.min(axis.getAxis()));
            assertEquals(1, item.max(axis.getAxis()));
            assertEquals(0, fluid.min(axis.getAxis()));
            assertEquals(1, fluid.max(axis.getAxis()));
        }
    }
}