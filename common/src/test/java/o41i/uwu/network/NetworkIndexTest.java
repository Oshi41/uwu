package o41i.uwu.network;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.*;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.wire.WireGeometry.Cell;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class NetworkIndexTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private final ServerNetworkManager manager = new ServerNetworkManager(null);
    private final iNetwork network = manager.create(new NetworkKey(new ChunkPos(-2, 3), 42));
    private final Storage storage = new Storage();

    private static final class UwuResource {
        private static final ResourceLocation ITEM =
                ResourceLocation.fromNamespaceAndPath("uwu", "item");
        private static final ResourceLocation FLUID =
                ResourceLocation.fromNamespaceAndPath("uwu", "fluid");
    }

    @Test
    void resourceMembershipPersistsAfterNetworksMerge() {
        var source = new BlockSource(null, BlockPos.ZERO);
        var remote = new BlockSource(null, BlockPos.ZERO.east());
        network.reconcileResources(java.util.Map.of(UwuResource.ITEM, java.util.Map.of(source, Set.of(Direction.DOWN))), Set.of());
        var other = manager.create(new NetworkKey(new ChunkPos(1, 0), 43));
        other.reconcileResources(java.util.Map.of(UwuResource.FLUID, java.util.Map.of(remote, Set.of(Direction.UP))), Set.of());
        var merged = manager.merge(Set.of(network, other));
        assertEquals(Set.of(Direction.DOWN), merged.faces(source, UwuResource.ITEM));
        assertEquals(Set.of(Direction.UP), merged.faces(remote, UwuResource.FLUID));
        manager.loadAdditional(manager.save(new CompoundTag(), null), null);
        var restored = manager.fromSource(source).findFirst().orElseThrow();
        assertEquals(Set.of(Direction.DOWN), restored.faces(source, UwuResource.ITEM));
        assertEquals(Set.of(Direction.UP), restored.faces(remote, UwuResource.FLUID));
    }

    @Test
    void topologyKeepsResourcesOnTheSameFaceInSeparateNetworks() {
        var resources = Set.of(UwuResource.ITEM, UwuResource.FLUID);
        var pos = BlockPos.ZERO;
        var next = pos.east();
        var proxy = (iNetworkManager) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{iNetworkManager.class}, (ignored, method, args) -> {
                    return switch (method.getName()) {
                        case "wireResources" -> args[0].equals(pos) || args[0].equals(next) ? resources : Set.of();
                        case "wireCell" -> args[0].equals(pos) || args[0].equals(next)
                                ? new Cell(false, Set.of(Direction.DOWN)) : Cell.AIR;
                        case "create" ->
                                manager.create(new NetworkKey(new ChunkPos((BlockPos) args[0]), 42, manager.fromSource(new BlockSource(null, pos)).count() + 1));
                        default -> method.invoke(manager, args);
                    };
                });
        new WireTopology(proxy).rebuild(Set.of(pos), Set.of());
        var first = manager.fromSource(new BlockSource(null, pos)).toList();
        var second = manager.fromSource(new BlockSource(null, next)).toList();
        assertEquals(2, first.size());
        assertEquals(Set.copyOf(first), Set.copyOf(second));
        for (var resource : resources)
            assertEquals(1, first.stream().filter(owner -> owner.faces(new BlockSource(null, pos), resource).contains(Direction.DOWN)).count());
        var merged = manager.merge(Set.copyOf(first));
        new WireTopology(proxy).rebuild(Set.of(pos), Set.of(merged));
        assertEquals(List.of(merged), manager.fromSource(new BlockSource(null, pos)).toList());
        for (var resource : resources) {
            assertEquals(Set.of(Direction.DOWN), merged.faces(new BlockSource(null, pos), resource));
            assertEquals(Set.of(Direction.DOWN), merged.faces(new BlockSource(null, next), resource));
        }
    }

    @Test
    void managerOperationsAreAvailableThroughInterface() {
        iNetworkManager access = manager;
        var source = new BlockSource(null, BlockPos.ZERO);
        network.onAdd(source, storage);
        manager.setDirty(false);

        assertSame(network, access.fromSource(source).findFirst().orElseThrow());
        assertSame(network, access.merge(Set.of(network)));
        access.markDirty();
        assertTrue(manager.isDirty());
    }

    @Test
    void oldestNetworkAbsorbsLargerNetworksAndPersistsOnlyTheSurvivor() {
        var younger = manager.create(new NetworkKey(new ChunkPos(2, 0), 43));
        var shared = new BlockSource(null, BlockPos.ZERO);
        var remote = new BlockSource(null, new BlockPos(32, 0, 0));
        var second = new Storage();
        network.onAdd(shared, storage);
        younger.onAdd(shared, storage);
        younger.onAdd(shared, second);
        younger.onAdd(remote, null);
        younger.onAdd(remote.asChunkSource(), null);
        manager.setDirty(false);

        assertSame(network, manager.merge(Set.of(younger, network)));
        assertTrue(manager.isDirty());
        assertFalse(younger.iterator().hasNext());
        assertEquals(Set.of(storage, second), Set.copyOf(network.storages(shared).toList()));
        assertEquals(List.of(network), manager.fromSource(shared).toList());
        assertEquals(List.of(network), manager.fromSource(remote).toList());
        assertEquals(List.of(network), manager.fromSource(remote.asChunkSource()).toList());

        manager.loadAdditional(manager.save(new CompoundTag(), null), null);
        var restored = manager.fromSource(shared).findFirst().orElseThrow();
        assertEquals(network.id(), restored.id());
        assertEquals(List.of(restored), manager.fromSource(remote).toList());
        restored.onRemoved(remote, null);
        assertEquals(List.of(restored), manager.fromSource(remote.asChunkSource()).toList());
    }

    @Test
    void largestNetworkWinsWhenCreationTicksMatch() {
        var larger = manager.create(new NetworkKey(new ChunkPos(0, 0), network.id().ticks()));
        var first = new BlockSource(null, BlockPos.ZERO);
        network.onAdd(first, storage);
        larger.onAdd(first.move(Direction.EAST), null);
        larger.onAdd(first.move(Direction.WEST), null);

        assertSame(larger, manager.merge(Set.of(network, larger)));
        assertEquals(List.of(larger), manager.fromSource(first).toList());
        assertEquals(List.of(storage), larger.storages(first).toList());
    }

    @Test
    void sourceChangesUpdateSharedManagerIndexesAndRetainChunkReferences() {
        var first = new BlockSource(null, new BlockPos(-17, 64, 48));
        var second = new BlockSource(null, new BlockPos(-18, 64, 48));
        var chunk = new ChunkSource(null, new ChunkPos(-2, 3));

        network.onAdd(first, storage);
        network.onAdd(second, storage);
        assertTrue(manager.fromSource(first).anyMatch(value -> value == network));
        assertTrue(manager.fromSource(chunk).anyMatch(value -> value == network));

        network.onRemoved(first, storage);
        assertTrue(manager.fromSource(first).findAny().isEmpty());
        assertTrue(manager.fromSource(chunk).anyMatch(value -> value == network));

        network.onRemoved(second, storage);
        assertTrue(manager.fromSource(chunk).findAny().isEmpty());
    }

    @Test
    void activeSizeCountsOnlySourcesWithLiveStorageHandles() {
        var active = new BlockSource(null, BlockPos.ZERO);
        var dormant = active.move(Direction.EAST);
        network.onAdd(active, storage);
        network.onAdd(dormant, null);

        assertEquals(2, network.size());
        assertEquals(1, network.activeSize());

        network.onUnload(active.asChunkSource());
        assertEquals(0, network.activeSize());
    }

    @Test
    void itemRegistrationsAreIndexedAndRemovedWithTheirNetworkNode() {
        var source = new ItemStackSource(new ItemStack(Items.STONE));
        network.onAdd(source, storage);

        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        assertEquals(List.of(storage), network.storages(source).toList());

        network.onRemoved(source, storage);
        assertTrue(manager.fromSource(source).findAny().isEmpty());
        assertTrue(network.storages(source).findAny().isEmpty());
    }

    @Test
    void managerKeepsSharedSourceUntilEveryNetworkRemovesIt() {
        var source = new BlockSource(null, new BlockPos(4, 64, 8));
        var other = manager.create(new NetworkKey(new ChunkPos(0, 0), 43));
        network.onAdd(source, storage);
        other.onAdd(source, storage);

        assertEquals(2, manager.fromSource(source).count());
        network.onRemoved(source, storage);
        assertTrue(manager.fromSource(source).anyMatch(value -> value == other));
        other.onRemoved(source, storage);
        assertTrue(manager.fromSource(source).findAny().isEmpty());
    }

    @Test
    void persistedSourcesRebuildManagerIndexesWithoutPersistingStorageHandles() {
        var source = new BlockSource(null, new BlockPos(-17, 64, 48));
        var chunk = new ChunkSource(null, new ChunkPos(-2, 3));
        network.onAdd(source, storage);
        network.onAdd(chunk, null);
        var data = new CompoundTag();
        network.saveAdditional(data, null);

        var restored = manager.create(new NetworkKey());
        restored.loadAdditional(data, null);
        assertEquals(network.id(), restored.id());
        assertTrue(manager.fromSource(source).anyMatch(value -> value == restored));
        assertTrue(manager.fromSource(chunk).anyMatch(value -> value == restored));
        assertTrue(restored.storages(source).findAny().isEmpty());

        restored.onRemoved(source, null);
        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        network.onRemoved(source, storage);
    }

    @Test
    void managerRestoresEmptyNodesAndOnlyExplicitChunkRegistrations() {
        var local = new BlockSource(null, BlockPos.ZERO);
        var remote = new BlockSource(null, new BlockPos(32, 0, 0));
        network.onAdd(local, null);
        network.onAdd(local.asChunkSource(), null);
        network.onAdd(remote, storage);
        assertTrue(manager.isDirty());

        var saved = manager.save(new CompoundTag(), null);
        manager.loadAdditional(saved, null);
        assertFalse(manager.isDirty());
        var restored = manager.fromSource(local).findFirst().orElseThrow();
        assertNotSame(network, restored);
        assertEquals(List.of(restored), manager.fromSource(remote.asChunkSource()).toList());
        assertTrue(restored.storages(remote).findAny().isEmpty());

        restored.onRemoved(local, null);
        restored.onRemoved(remote, null);
        assertTrue(manager.isDirty());
        assertEquals(List.of(restored), manager.fromSource(local.asChunkSource()).toList());
        assertTrue(manager.fromSource(remote.asChunkSource()).findAny().isEmpty());
    }

    @Test
    void dispatchCanRemoveEveryNetworkAndHandleFromTheSameSource() {
        var source = new BlockSource(null, BlockPos.ZERO);
        var other = manager.create(new NetworkKey());
        network.onAdd(source, storage);
        network.onAdd(source, new Storage());
        other.onAdd(source, storage);

        var handles = network.storages(source);
        manager.fromSource(source).forEach(member -> member.onRemoved(source, null));
        assertEquals(2, handles.count());
        assertTrue(manager.fromSource(source).findAny().isEmpty());
        assertTrue(manager.fromSource(source.asChunkSource()).findAny().isEmpty());
    }

    @Test
    void itemIndexSurvivesChangesToTheLiveStackCount() {
        var stack = new ItemStack(Items.STONE, 3);
        network.onAdd(new ItemStackSource(stack), storage);
        stack.setCount(0);

        var lookup = new ItemStackSource(new ItemStack(Items.STONE));
        assertEquals(List.of(network), manager.fromSource(lookup).toList());
        network.onRemoved(lookup, null);
        assertFalse(network.iterator().hasNext());
    }

    @Test
    void unresolvedEntityRestoresByTypeAndUuidWithoutAHandle() {
        var source = new EntitySource<>(new ItemEntity(EntityType.ITEM, null));
        network.onAdd(source, storage);
        var saved = manager.save(new CompoundTag(), null);
        manager.loadAdditional(saved, null);
        var restored = manager.fromSource(source).findFirst().orElseThrow();
        assertTrue(restored.storages(source).findAny().isEmpty());
    }

    @Test
    void duplicateLegacyKeysAreSeparatedOnceAndStayStableAcrossSaves() {
        var first = new BlockSource(null, BlockPos.ZERO);
        var second = first.move(Direction.EAST);
        network.onAdd(first, null);
        manager.create(new NetworkKey(network.id().position(), network.id().ticks())).onAdd(second, null);

        manager.loadAdditional(manager.save(new CompoundTag(), null), null);
        var left = manager.fromSource(first).findFirst().orElseThrow().id();
        var right = manager.fromSource(second).findFirst().orElseThrow().id();
        assertNotEquals(left, right);
        assertTrue(manager.isDirty());

        manager.loadAdditional(manager.save(new CompoundTag(), null), null);
        assertEquals(left, manager.fromSource(first).findFirst().orElseThrow().id());
        assertEquals(right, manager.fromSource(second).findFirst().orElseThrow().id());
        assertFalse(manager.isDirty());
    }

    @Test
    void workerRequestsLeaveServerMembershipAndCachedRoutesIntact() {
        var source = new BlockSource(null, BlockPos.ZERO);
        network.onAdd(source, storage);
        var cached = network.routes();

        CompletableFuture.runAsync(() -> {
            network.onRemoved(source, null);
            network.onAdd(source.move(Direction.EAST), storage);
            network.invalidateRoutes();
            assertNotSame(cached, network.routes());
            assertTrue(network.recalculateRoutes().all().findAny().isEmpty());
        }).join();

        assertSame(cached, network.routes());
        assertEquals(1, network.size());
        assertEquals(List.of(storage), network.storages(source).toList());
        assertTrue(manager.fromSource(source.move(Direction.EAST)).findAny().isEmpty());
    }

    @Test
    void chunksCannotHoldStorageHandles() {
        var chunk = new ChunkSource(null, new ChunkPos(0, 0));
        var routes = network.routes();
        network.onAdd(chunk, storage);

        assertFalse(network.iterator().hasNext());
        assertTrue(manager.fromSource(chunk).findAny().isEmpty());
        assertSame(routes, network.routes());
    }

    @Test
    void customSourcesParticipateInManagerIndexing() {
        var custom = new iSource<Object>() {
            @Override public int hashCode() { return 1; }
            @Override public boolean equals(Object obj) { return obj == this; }
            @Override public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {}
            @Override public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {}
        };
        network.onAdd(custom, storage);
        assertEquals(List.of(network), manager.fromSource(custom).toList());
        network.onRemoved(custom, storage);
        assertTrue(manager.fromSource(custom).findAny().isEmpty());
    }

    @Test
    void hooksReportEachHandleOnceAcrossPartialRemovalAndUnload() {
        var added = new ArrayList<iUniStorage<?>>();
        var removed = new ArrayList<iUniStorage<?>>();
        var members = new ArrayList<iSource<?>>();
        var observed = new Network(manager, new NetworkKey()) {
            @Override
            protected void afterAdd(iSource<?> source) {
                members.add(source);
            }

            @Override
            protected void afterRemove(iSource<?> source) {
                members.remove(source);
            }

            @Override
            protected void afterAdd(iSource<?> source, @NotNull iUniStorage<?> handle) {
                assertNotNull(handle);
                added.add(handle);
            }

            @Override
            protected void afterRemove(iSource<?> source, @NotNull iUniStorage<?> handle) {
                assertNotNull(handle);
                removed.add(handle);
            }
        };
        var source = new BlockSource(null, BlockPos.ZERO);
        var second = new Storage();
        observed.onAdd(source, storage);
        observed.onAdd(source, storage);
        observed.onAdd(source, second);
        observed.onRemoved(source, storage);
        observed.onUnload(source.asChunkSource());
        assertEquals(List.of(source, source.asChunkSource()), members);
        observed.onRemoved(source, null);

        assertTrue(members.isEmpty());
        assertEquals(List.of(storage, second), added);
        assertEquals(added, removed);
    }

    @Test
    void partialStorageRemovalKeepsTheSourceAndOtherHandles() {
        var source = new BlockSource(null, new BlockPos(4, 64, 8));
        var second = new Storage();
        network.onAdd(source, storage);
        network.onAdd(source, second);

        network.onRemoved(source, storage);

        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        assertEquals(List.of(second), network.storages(source).toList());
        network.onRemoved(source, null);
        assertTrue(manager.fromSource(source).findAny().isEmpty());
    }

    @Test
    void oneSourceSupportsMultipleResourceStorages() {
        var source = new BlockSource(null, new BlockPos(4, 64, 8));
        var itemStorage = new Storage(UwuResource.ITEM);
        var fluidStorage = new Storage(UwuResource.FLUID);

        network.onAdd(source, itemStorage);
        network.onAdd(source, fluidStorage);

        assertEquals(List.of(itemStorage),
                network.storages(source).filter(s -> UwuResource.ITEM.equals(s.resource().id())).toList());
        assertEquals(List.of(fluidStorage),
                network.storages(source).filter(s -> UwuResource.FLUID.equals(s.resource().id())).toList());
        assertEquals(2, network.storages(source).count());

        network.onRemoved(source, itemStorage);
        assertTrue(network.storages(source).filter(s -> UwuResource.ITEM.equals(s.resource().id())).findAny().isEmpty());
        assertEquals(List.of(fluidStorage),
                network.storages(source).filter(s -> UwuResource.FLUID.equals(s.resource().id())).toList());
    }

    @Test
    void movingEntityRefreshesItsSourceAndChunkIndexes() {
        var entity = new ItemEntity(EntityType.ITEM, null);
        entity.setPos(12, 64, 4);
        var source = new EntitySource<>(entity);
        network.onAdd(source, storage);

        var oldChunk = new ChunkSource(null, entity.chunkPosition());
        assertTrue(manager.fromSource(oldChunk).anyMatch(value -> value == network));

        entity.setPos(256, 64, 4);
        network.onAdd(source, storage);

        var newChunk = new ChunkSource(null, entity.chunkPosition());
        assertNotEquals(oldChunk, newChunk);
        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        assertTrue(manager.fromSource(newChunk).anyMatch(value -> value == network));
        assertTrue(manager.fromSource(oldChunk).findAny().isEmpty());
    }

    @Test
    void unloadingOnlyReleasesHandlesInTheAffectedChunk() {
        var local = new BlockSource(null, new BlockPos(-17, 64, 48));
        var remote = new BlockSource(null, new BlockPos(-16, 64, 48));
        var chunk = new ChunkSource(null, new ChunkPos(-2, 3));
        network.onAdd(local, storage);
        network.onAdd(remote, storage);

        network.onUnload(chunk);
        assertTrue(network.storages(local).findAny().isEmpty());
        assertEquals(List.of(storage), network.storages(remote).toList());
        assertEquals(List.of(network), manager.fromSource(chunk).toList());
        network.onLoad(chunk);
        assertEquals(List.of(network), manager.fromSource(local).toList());
        network.onRemoved(local, null);
        assertTrue(manager.fromSource(chunk).findAny().isEmpty());
    }

    @Test
    void publicCollectionViewsCannotBeMutated() {
        var source = new BlockSource(null, new BlockPos(4, 64, 8));
        network.onAdd(source, storage);

        var iterator = network.iterator();
        assertSame(source, iterator.next());
        assertThrows(UnsupportedOperationException.class, iterator::remove);
        assertFalse(iterator.hasNext());
        assertThrows(UnsupportedOperationException.class, () -> network.storages(source).toList().clear());
    }

    private record Storage(iWireResource<Object> resource) implements iUniStorage<Object> {
            private Storage() {
                this(UwuResource.ITEM);
            }

            private Storage(ResourceLocation resourceId) {
                this(new iWireResource<>() {
                    @Override
                    public ResourceLocation id() {
                        return resourceId;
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
                return List.of();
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
