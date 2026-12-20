package o41i.uwu.network;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.*;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.network.WireRoutes.Cell;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

import static net.minecraft.core.Direction.*;
import static org.junit.jupiter.api.Assertions.*;

class WireNetworkTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private final Map<BlockPos, Cell> cells = new HashMap<>();
    private final WireNetworkManager manager = new WireNetworkManager();
    private final WireNetwork network = createNetwork();

    private WireNetwork createNetwork() {
        return new WireNetwork(null, manager) {
            @Override Cell read(BlockPos pos) { return cells.getOrDefault(pos, Cell.AIR); }
        };
    }

    private final BlockPos origin = new BlockPos(14, 64, 4);
    private final ChunkSource chunk = new ChunkSource(null, origin);
    private final Storage a = new Storage();
    private final Storage b = new Storage();
    private final Storage c = new Storage();

    private BlockSource add(BlockPos pos, Storage... values) {
        var block = new BlockSource(null, pos);
        assertTrue(network.add(block, values));
        return block;
    }

    private void wire(BlockPos pos, Direction... faces) {
        cells.put(pos, new Cell(false, Set.of(faces)));
    }

    @Test
    void routesRequireAnUnbrokenWireAndLoadedChunks() {
        var other = new ChunkSource(null, origin.east(4));
        network.add(chunk);
        var from = add(origin, a);
        var to = add(origin.east(4), b);
        var routes = network.connections();
        wire(origin.east(), DOWN);
        wire(origin.east(3), DOWN);
        assertTrue(network.add(other));
        assertFalse(network.add(other));
        assertTrue(routes.isEmpty());

        var bridge = new BlockSource(null, origin.east(2));
        wire(bridge.owner().pos(), DOWN);
        assertTrue(network.update(bridge));
        assertEquals(Set.of(b), routes.get(a));
        assertEquals(Set.of(a), routes.get(b));
        assertFalse(network.update(bridge));
        cells.remove(bridge.owner().pos());
        assertTrue(network.update(bridge));
        assertTrue(routes.isEmpty());

        wire(bridge.owner().pos(), DOWN);
        assertTrue(network.update(other));
        assertTrue(network.remove(other));
        assertFalse(network.is(to));
        assertTrue(network.is(from));
        assertTrue(routes.isEmpty());
        assertFalse(manager.nodes().containsKey(to));
        assertTrue(network.add(other));
        assertFalse(network.is(to));
        assertTrue(network.add(to, c));
        assertEquals(Set.of(c), routes.get(a));
        assertTrue(network.remove(to));
        assertFalse(network.remove(to));
        network.remove(other);
        network.add(other);
        assertFalse(network.is(to));
        assertTrue(routes.isEmpty());
    }

    @Test
    void terminalCannotBridgeTwoWireComponents() {
        network.add(chunk);
        wire(origin.west(), DOWN);
        wire(origin.west(3), DOWN);
        add(origin, a);
        var middle = add(origin.west(2), b);
        add(origin.west(4), c);
        assertEquals(Set.of(a, c), network.connections().get(b));
        assertEquals(Set.of(b), network.connections().get(a));
        assertFalse(network.add(middle, b));
        assertFalse(network.update(middle));
        assertTrue(network.remove(middle, b));
        assertFalse(network.is(middle));
        assertTrue(network.connections().isEmpty());
    }

    @Test
    void oppositeFacesNeedACornerToConnect() {
        network.add(chunk);
        wire(origin, UP, DOWN);
        add(origin.above(), a);
        add(origin.below(), b);
        assertTrue(network.connections().isEmpty());
        wire(origin, UP, DOWN, WEST);
        assertTrue(network.update(chunk));
        assertEquals(Set.of(b), network.connections().get(a));
    }

    @Test
    void followsSurfaceBendsAndRejectsObstructedWraps() {
        network.add(chunk);
        wire(origin, DOWN);
        wire(origin.east().below(), WEST);
        add(origin.west(), a);
        add(origin.east().below(2), b);
        assertTrue(network.connections().containsEntry(a, b));
        cells.put(origin.east(), Cell.CLOSED);
        assertTrue(network.update(chunk));
        assertTrue(network.connections().isEmpty());
        wire(origin, DOWN, EAST);
        wire(origin.above(), EAST);
        add(origin.above(2), c);
        assertEquals(Set.of(c), network.connections().get(a));
    }

    @Test
    void explicitRegistrationAndPartialRemoval() {
        network.add(chunk);
        wire(origin.west(), DOWN);
        var source = add(origin, a, b);
        assertTrue(network.add(source, a, c));
        assertFalse(network.add(source, a));
        assertFalse(network.update(chunk));
        assertEquals(Set.of(a, b, c), network.nodes().get(source));
        add(origin.west(2), b);
        add(origin.west().below(), c);
        assertTrue(network.remove(source, a));
        assertFalse(network.remove(source, a));
        assertEquals(Set.of(b, c), manager.nodes().get(source));
        assertEquals(Set.of(network), manager.from(source));
        assertTrue(network.remove(source));
        assertTrue(manager.from(source).isEmpty());
        assertEquals(Set.of(network), manager.from(b));
        assertEquals(Set.of(c), network.connections().get(b));
        assertFalse(network.connections().containsValue(a));
        assertThrows(UnsupportedOperationException.class, () -> network.nodes().clear());
    }

    @Test
    void movingEntityUpdatesRoutes() {
        network.add(chunk);
        wire(origin.west(), DOWN);
        add(origin, a);
        var entity = new ItemEntity(EntityType.ITEM, null);
        entity.setPos(12, 64, 4);
        var source = new EntitySource<>(entity);
        assertTrue(network.add(source, b));
        assertEquals(Set.of(b), network.connections().get(a));
        entity.setPos(10, 64, 4);
        assertTrue(network.update(source));
        assertTrue(network.connections().isEmpty());
        assertTrue(network.remove(new EntitySource<>(entity)));
        assertTrue(network.add(source, b));
        assertTrue(network.remove(chunk));
        assertTrue(network.entities().isEmpty());
    }

    @Test
    void stackNeedsAnAttachmentAndKeepsAStableKey() {
        network.add(chunk);
        wire(origin.west(), DOWN);
        add(origin, a);
        var stack = new ItemStack(Items.STONE);
        var source = new ItemStackSource(stack);
        assertTrue(network.add(source, b));
        assertTrue(network.connections().isEmpty());
        var attachment = add(origin.west(2), b);
        assertTrue(manager.items().containsEntry(source, b));
        assertEquals(Set.of(b), network.connections().get(a));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Changed"));
        assertTrue(network.is(new ItemStackSource(new ItemStack(Items.STONE, 32))));
        assertFalse(network.is(new ItemStackSource(stack)));
        assertTrue(network.remove(source));
        assertTrue(manager.items().isEmpty());
        assertEquals(Set.of(b), network.connections().get(a));
        assertTrue(network.remove(attachment));
        assertTrue(network.connections().isEmpty());
    }

    @Test
    void wireOnlyChunkSurvivesUnloadAndReactivatesTheRoute(@TempDir Path directory) throws IOException {
        var middle = new ChunkSource(null, origin.east(2));
        var last = new ChunkSource(null, origin.east(18));
        network.add(chunk);
        network.add(last);
        network.setDirty(false);
        assertTrue(network.add(middle));
        assertTrue(network.isDirty());
        for (int i = 1; i < 18; i++) wire(origin.east(i), DOWN);
        add(origin, a);
        add(origin.east(18), b);
        assertEquals(Set.of(b), manager.connections().get(a));

        manager.chunkChanged(middle, false);
        var file = directory.resolve("uwu_wire_test.dat");
        network.save(file.toFile(), null);
        assertFalse(network.isDirty());
        assertFalse(network.is(middle));
        assertTrue(manager.from(middle).isEmpty());
        assertTrue(manager.connections().isEmpty());
        assertEquals(Set.of(network), manager.savedIn(middle));
        assertTrue(network.positions(middle.owner().pos()).isEmpty());

        var freshManager = new WireNetworkManager();
        var saved = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        var restored = WireNetwork.load(null, freshManager, saved.getCompound("data"));
        assertEquals(network.savedChunks(), restored.savedChunks());
        assertEquals(Set.of(restored), freshManager.savedIn(middle));
        assertTrue(restored.chunks().isEmpty());
        assertFalse(restored.isDirty());
        freshManager.chunkChanged(middle, true);
        assertTrue(restored.is(middle));
        assertFalse(restored.isDirty());

        manager.chunkChanged(middle, true);
        assertEquals(Set.of(b), manager.connections().get(a));
        manager.chunkChanged(middle, false);
        cells.remove(origin.east(8));
        manager.chunkChanged(middle, true);
        assertTrue(manager.connections().isEmpty(), "Reactivation must read current wire states");
    }

    @Test
    void permanentRemovalAffectsOnlyTheChosenNetwork() {
        var other = createNetwork();
        network.add(chunk);
        other.add(chunk);
        add(origin, a);
        manager.chunkChanged(chunk, false);
        assertEquals(Set.of(network, other), manager.savedIn(chunk));
        network.setDirty(false);
        assertTrue(network.forgetChunk(chunk));
        assertTrue(network.isDirty());
        assertFalse(network.forgetChunk(chunk));
        assertTrue(network.savedChunks().isEmpty());
        assertEquals(Set.of(other), manager.savedIn(chunk));
        manager.chunkChanged(chunk, true);
        assertEquals(Set.of(other), manager.from(chunk));
        assertFalse(network.is(chunk));
        var restored = WireNetwork.load(null, manager, network.save(new CompoundTag(), null));
        assertTrue(restored.savedChunks().isEmpty());
    }

    @Test
    void legacyNodesRestoreImplicitMembershipWithoutInventingStorageHandles() {
        var tag = new CompoundTag();
        tag.putLongArray("Nodes", new long[] {origin.asLong(), origin.above().asLong()});
        var restored = WireNetwork.load(null, manager, tag);
        assertEquals(Set.of(restored), manager.savedIn(chunk));
        manager.chunkChanged(chunk, true);
        assertTrue(restored.nodes().isEmpty());
        assertTrue(restored.is(chunk));
        assertTrue(restored.remove(new BlockSource(null, origin)));
        assertEquals(Set.of(restored), manager.savedIn(chunk));
        assertTrue(restored.remove(new BlockSource(null, origin.above())));
        assertTrue(manager.savedIn(chunk).isEmpty());
        assertTrue(manager.from(chunk).isEmpty());
    }

    @Test
    void savedPositionsRoundTripAcrossNegativeChunkBoundaries() {
        var pos = new BlockPos(-1, -30, -17);
        var block = add(pos, a);
        add(pos.east(), b);
        assertTrue(network.isDirty());
        var restored = WireNetwork.load(null, manager, network.save(new CompoundTag(), null));
        assertTrue(restored.nodes().isEmpty());
        assertEquals(Set.of(pos), restored.positions(new ChunkPos(pos)));
        assertFalse(restored.isDirty());
        assertTrue(restored.remove(block));
        assertTrue(restored.isDirty());
        assertTrue(restored.positions(new ChunkPos(pos)).isEmpty());
        assertEquals(Set.of(pos.east()), restored.positions(new ChunkPos(pos.east())));
    }

    @Test
    void networkIdentityAndCreationLocationSurviveRestore() {
        var created = new WireNetwork(null, manager, "wire_-2_3_42_0_64_48",
                42, new ChunkPos(-2, 3));
        var restored = WireNetwork.load(null, manager, created.save(new CompoundTag(), null));
        assertEquals(created.name(), restored.name());
        assertEquals(created.createdTime(), restored.createdTime());
        assertEquals(created.createdChunk(), restored.createdChunk());
    }

    @Test
    void unloadingBeforeActivationClearsLiveEntriesButKeepsSavedPositions() {
        var source = add(origin, a, b);
        assertEquals(Set.of(network), manager.from(chunk));
        network.setDirty(false);
        assertTrue(network.remove(chunk));
        assertFalse(network.remove(chunk));
        assertFalse(network.isDirty());
        assertEquals(Set.of(origin), network.positions(chunk.owner().pos()));
        assertTrue(manager.from(chunk).isEmpty());
        assertTrue(manager.from(source).isEmpty());
        assertTrue(manager.nodes().isEmpty());
        assertTrue(manager.from(a).isEmpty());
        assertTrue(manager.from(b).isEmpty());
    }

    @Test
    void globalIndexRetainsSharedEntriesUntilLastNetworkLeaves() {
        var other = createNetwork();
        wire(origin.west(), DOWN);
        var left = new BlockSource(null, origin);
        var right = new BlockSource(null, origin.west(2));
        for (var n : List.of(network, other)) {
            n.add(chunk);
            n.add(left, a);
            n.add(right, b);
        }
        assertEquals(Set.of(network, other), manager.from(left));
        assertEquals(Set.of(network, other), manager.from(a));
        assertEquals(Set.of(network, other), manager.from(chunk));
        assertEquals(Set.of(b), manager.connections().get(a));
        assertThrows(UnsupportedOperationException.class, () -> manager.nodes().clear());
        network.remove(chunk);
        assertEquals(Set.of(other), manager.from(left));
        assertEquals(Set.of(other), manager.from(a));
        assertEquals(Set.of(a), manager.nodes().get(left));
        assertEquals(Set.of(b), manager.connections().get(a));
        cells.clear();
        assertTrue(other.update(chunk));
        assertTrue(manager.connections().isEmpty());
        other.remove(chunk);
        assertTrue(manager.from(chunk).isEmpty());
        assertTrue(manager.from(a).isEmpty());
        assertTrue(manager.nodes().isEmpty());
    }

    private static class Storage implements iUniStorage<Object> {
        public List<iUniStack<Object>> stacks() { return List.of(); }
        public iTransferResult<Object> extract(List<iUniStack<Object>> stacks, boolean simulate) { throw new AssertionError(); }
        public iTransferResult<Object> insert(List<iUniStack<Object>> stacks, boolean simulate) { throw new AssertionError(); }
    }
}
