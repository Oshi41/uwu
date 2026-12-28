package o41i.uwu.network;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iRoutes;
import o41i.uwu.api.network.iRoutes.Endpoint;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.wire.WireGeometry.Cell;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;

import static net.minecraft.core.Direction.*;
import static org.junit.jupiter.api.Assertions.*;

class NetworkRoutesTest {
    private static final ResourceLocation ITEM = ResourceLocation.parse("uwu:item");
    private static final ResourceLocation FLUID = ResourceLocation.parse("uwu:fluid");
    private final BlockPos origin = BlockPos.ZERO;
    private final NetworkKey key = new NetworkKey();
    private final Map<BlockPos, Cell> cells = new HashMap<>();
    private final Map<BlockPos, List<Endpoint>> terminals = new TreeMap<>();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private void wire(BlockPos pos, Direction... faces) {
        cells.put(pos, new Cell(false, Set.of(faces)));
    }

    private Endpoint terminal(BlockPos pos, ResourceLocation resource) {
        var endpoint = new Endpoint(new BlockSource(null, pos), new Storage(resource));
        terminals.computeIfAbsent(pos, ignored -> new ArrayList<>()).add(endpoint);
        cells.put(pos, Cell.CLOSED);
        return endpoint;
    }

    private iRoutes calculate() {
        return new NetworkRoutes(key, resource -> new WireRoutes(pos -> cells.getOrDefault(pos, Cell.AIR)), terminals);
    }

    @Test
    void networkRoutesEachResourceOnlyOnItsOwnWires() {
        wire(origin, DOWN);
        wire(origin.east(), DOWN);
        terminal(origin.west(), ITEM);
        terminal(origin.east(2), ITEM);
        terminal(origin.west(), FLUID);
        terminal(origin.east(2), FLUID);
        var routes = new NetworkRoutes(key, resource -> new WireRoutes(pos ->
                resource.equals(FLUID) && pos.equals(origin.east()) ? Cell.CLOSED : cells.getOrDefault(pos, Cell.AIR)), terminals);
        assertEquals(2, routes.forResource(ITEM).count());
        assertEquals(0, routes.forResource(FLUID).count());
    }

    @Test
    void resourceSpecificGeometryCannotCrossIncompatibleWire() {
        wire(origin, DOWN);
        wire(origin.east(), DOWN);
        var itemCells = Map.of(origin, cells.get(origin), origin.east(), Cell.CLOSED);
        terminal(origin.west(), ITEM);
        terminal(origin.east(2), ITEM);
        var itemRoutes = new NetworkRoutes(key, resource -> new WireRoutes(pos -> itemCells.getOrDefault(pos, Cell.AIR)), terminals);
        assertEquals(0, itemRoutes.all().count());
    }

    @Test
    void disconnectedResourcePathsBothRouteInOneNetwork() {
        var fluidWire = origin.south(4);
        terminal(origin.west(), ITEM);
        terminal(origin.east(), ITEM);
        terminal(fluidWire.west(), FLUID);
        terminal(fluidWire.east(), FLUID);
        var routes = new NetworkRoutes(key, resource -> new WireRoutes(pos ->
                pos.equals(resource.equals(ITEM) ? origin : fluidWire)
                        ? new Cell(false, Set.of(DOWN)) : cells.getOrDefault(pos, Cell.AIR)), terminals);
        assertEquals(2, routes.forResource(ITEM).count());
        assertEquals(2, routes.forResource(FLUID).count());
        assertEquals(4, routes.all().count());
        assertTrue(routes.all().allMatch(route -> route.from().storage().resource().id().equals(route.to().storage().resource().id())));
    }

    @Test
    void straightRunIndexesCompatibleTerminalsInStableOrder() {
        wire(origin, DOWN);
        wire(origin.east(), DOWN);
        var right = terminal(origin.east(2), ITEM);
        var left = terminal(origin.west(), ITEM);
        var middle = terminal(origin.below(), ITEM);
        terminal(origin.west(), FLUID);
        terminal(origin.east(2), FLUID);
        var routes = calculate();
        assertSame(key, routes.network());
        assertEquals(8, routes.all().count());
        assertEquals(6, routes.forResource(ITEM).count());
        assertEquals(2, routes.forResource(FLUID).count());
        assertEquals(3, routes.from(left.source()).count());
        assertEquals(List.of(middle, right), routes.from(left.storage()).map(iRoutes.Route::to).toList());
        assertEquals(routes.all().toList(), calculate().all().toList());
    }

    @Test
    void insideCornerTurnsOntoWall() {
        wire(origin.east(), DOWN);
        wire(origin, DOWN, WEST);
        wire(origin.above(), WEST);
        terminal(origin.east(2), ITEM);
        terminal(origin.above(2), ITEM);
        assertEquals(2, calculate().all().count());
    }

    @Test
    void outsideCornerRequiresLoadedAirInGap() {
        var edge = new BlockPos(15, 64, 15);
        wire(edge, SOUTH);
        wire(edge.east().south(), WEST);
        terminal(edge.west(), ITEM);
        terminal(edge.east().south(2), ITEM);
        assertEquals(2, calculate().all().count());
        cells.put(edge.east(), Cell.of(null));
        assertEquals(0, calculate().all().count());
    }

    @Test
    void terminalAloneCannotBridgeSplitComponents() {
        var left = terminal(origin.west(), ITEM);
        var shared = terminal(origin.east(), ITEM);
        terminal(origin.east(3), ITEM);
        assertEquals(0, calculate().all().count());
        wire(origin, DOWN);
        wire(origin.east(2), DOWN);
        var routes = calculate();
        assertEquals(4, routes.all().count());
        assertEquals(List.of(shared), routes.from(left.source()).map(iRoutes.Route::to).toList());
        assertEquals(2, routes.from(shared.storage()).count());
    }

    @Test
    void oppositeFacesRemainSeparateAndDuplicateContactsCollapse() {
        wire(origin, UP, DOWN);
        var bottom = terminal(origin.below(), ITEM);
        var top = terminal(origin.above(), ITEM);
        var west = terminal(origin.west(), ITEM);
        var east = terminal(origin.east(), ITEM);
        var routes = calculate();
        assertEquals(10, routes.all().count());
        assertEquals(List.of(bottom, east, top), routes.from(west.storage()).map(iRoutes.Route::to).toList());
        assertTrue(routes.from(bottom.storage()).noneMatch(route -> route.to().equals(top)));
        wire(origin, UP, DOWN, NORTH);
        assertEquals(12, calculate().all().count());
    }

    @Test
    void missingChunkCannotSupplyWireOrStorage() {
        var manager = new ServerNetworkManager(null);
        var network = manager.create(key);
        network.onAdd(new BlockSource(null, origin), new Storage(ITEM));
        network.onAdd(new BlockSource(null, origin.east()), new Storage(ITEM));
        assertSame(Cell.CLOSED, manager.wireCell(origin));
        assertEquals(0, network.routes().all().count());
    }

    private record Storage(iWireResource<Object> resource) implements iUniStorage<Object> {
            Storage(ResourceLocation resource) {
                this(new iWireResource<>() {
                    @Override
                    public ResourceLocation id() {
                        return resource;
                    }

                    @Override
                    public int color() {
                        return 0xE60B4F3A;
                    }

                    @Override
                    public iUniStorage<Object> create(iSource<?> source) {
                        return null;
                    }
                });
            }

        @Override
        public List<iUniStack<Object>> stacks() {
            throw new AssertionError();
        }

        @Override
        public iTransferResult<Object> extract(List<iUniStack<Object>> stacks, boolean simulate) {
                throw new AssertionError();
            }

        @Override
        public iTransferResult<Object> insert(List<iUniStack<Object>> stacks, boolean simulate) {
                throw new AssertionError();
            }
        }
}
