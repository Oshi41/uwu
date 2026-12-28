package o41i.uwu.wire;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WireLaneGeometryTest {
    private static boolean touches(AABB box, Direction direction) {
        return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? box.max(direction.getAxis()) == 1 : box.min(direction.getAxis()) == 0;
    }

    @Test
    void adjacentStraightArmsMeetForEveryFaceAndLane() {
        for (Direction face : Direction.values()) {
            for (int index = 0; index < 4; index++) {
                var slot = new WireShape.Slot(index, 4);
                var shape = new WireShape.Layout(face, slot, WireShape.End.EDGE, WireShape.End.EDGE,
                        WireShape.End.EDGE, WireShape.End.EDGE).build();
                for (Direction direction : Direction.values()) {
                    if (direction.getAxis() == face.getAxis()) continue;
                    for (var layer : new net.minecraft.world.phys.shapes.VoxelShape[]{shape.body(), shape.stripe()}) {
                        assertTrue(layer.toAabbs().stream().anyMatch(box -> touches(box, direction)),
                                face + " " + slot + " " + direction);
                    }
                }
            }
        }
    }

    @Test
    void straightLanesAreSeparateAndHaveMatchingCrossSections() {
        for (Direction face : Direction.values()) {
            var item = new WireShape.Layout(face, new WireShape.Slot(0, 4), WireShape.End.EDGE, WireShape.End.EDGE,
                    WireShape.End.STOP, WireShape.End.STOP).build().body().bounds();
            var fluid = new WireShape.Layout(face, new WireShape.Slot(1, 4), WireShape.End.EDGE, WireShape.End.EDGE,
                    WireShape.End.STOP, WireShape.End.STOP).build().body().bounds();
            assertFalse(item.intersects(fluid), face.toString());
            Direction axis = face.getAxis() == Direction.Axis.X ? Direction.UP : Direction.EAST;
            assertEquals(0, item.min(axis.getAxis()));
            assertEquals(1, item.max(axis.getAxis()));
            assertEquals(0, fluid.min(axis.getAxis()));
            assertEquals(1, fluid.max(axis.getAxis()));
        }
    }

    @Test
    void registeredResourcesHaveStableDistinctSlots() {
        var resources = Set.of(ResourceLocation.parse("test:item"), ResourceLocation.parse("test:fluid"),
                ResourceLocation.parse("test:energy"), ResourceLocation.parse("test:redstone"));
        var slots = WireShape.Slot.forResources(resources);
        assertEquals(4, Set.copyOf(slots.values()).size());
        assertEquals(slots, WireShape.Slot.forResources(Set.copyOf(resources)));
        for (Direction face : Direction.values()) {
            for (boolean firstAxis : new boolean[]{true, false}) {
                var shapes = slots.values().stream().map(slot -> new WireShape.Layout(face, slot,
                        firstAxis ? WireShape.End.EDGE : WireShape.End.STOP,
                        firstAxis ? WireShape.End.EDGE : WireShape.End.STOP,
                        firstAxis ? WireShape.End.STOP : WireShape.End.EDGE,
                        firstAxis ? WireShape.End.STOP : WireShape.End.EDGE).build().body().bounds()).toList();
                for (int i = 0; i < shapes.size(); i++)
                    for (int j = i + 1; j < shapes.size(); j++) assertFalse(shapes.get(i).intersects(shapes.get(j)));
            }
        }
    }
}