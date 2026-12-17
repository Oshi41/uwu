package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WireGraphTest {
    private final WireGraph graph = new WireGraph();
    private final BlockPos from = new BlockPos(14, 64, 0);
    private final BlockPos to = from.east(4);

    private void connect() {
        graph.set(from.east(), 20);
        graph.set(from.east(2), 8);
        graph.set(from.east(3), 20);
    }

    @Test
    void addingAndRemovingBridgeInvalidatesCachedRoutes() {
        graph.set(from.east(), 20);
        graph.set(to.west(), 20);
        assertFalse(graph.connected(from, to, p -> true));
        connect();
        assertTrue(graph.connected(from, to, p -> true));
        graph.set(from.east(2), 0);
        assertFalse(graph.connected(from, to, p -> true));
        assertFalse(graph.connected(from, from, p -> true));
    }

    @Test
    void sharedBottleneckResetsNextTick() {
        connect();
        var path = graph.route(from, to, 1, p -> true, Long.MAX_VALUE);
        assertEquals(8, path.available());
        graph.charge(path, 5);
        assertEquals(3, graph.route(to, from, 1, p -> true, Long.MAX_VALUE).available());
        graph.charge(path, 3);
        assertEquals(0, graph.route(from, to, 1, p -> true, Long.MAX_VALUE).available());
        assertTrue(graph.connected(from, to, p -> true));
        assertEquals(8, graph.route(from, to, 2, p -> true, Long.MAX_VALUE).available());
    }

    @Test
    void cachedRouteCannotCrossMissingChunk() {
        connect();
        assertEquals(8, graph.route(from, to, 1, p -> true, Long.MAX_VALUE).available());
        assertEquals(0, graph.route(from, to, 1, p -> p.getX() < 16, Long.MAX_VALUE).available());
        assertEquals(0, graph.route(from, to, 1, p -> !p.equals(from.east(2)), Long.MAX_VALUE).available());
    }

    @Test
    void longerWidePathWinsAndSaturatedPathCanBeBypassed() {
        connect();
        for (int i = 0; i <= 4; i++) graph.set(from.south().east(i), 32);
        var path = graph.route(from, to, 1, p -> true, Long.MAX_VALUE);
        assertEquals(32, path.available());
        graph.charge(path, 32);
        assertEquals(8, graph.route(from, to, 1, p -> true, Long.MAX_VALUE).available());
    }
}
