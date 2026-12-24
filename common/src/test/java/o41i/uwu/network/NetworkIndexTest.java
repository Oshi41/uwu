package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.source.EntitySource;
import o41i.uwu.api.source.ItemStackSource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.transfer.iTransferResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NetworkIndexTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private final NetworkManager manager = new NetworkManager(null);
    private final Network network = new Network(manager, new NetworkKey(new ChunkPos(-2, 3), 42));
    private final Storage storage = new Storage();

    private static final class UwuResource {
        private static final ResourceLocation ITEM =
                ResourceLocation.fromNamespaceAndPath("uwu", "item");
        private static final ResourceLocation FLUID =
                ResourceLocation.fromNamespaceAndPath("uwu", "fluid");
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
        var other = new Network(manager, new NetworkKey(new ChunkPos(0, 0), 43));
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

        var restored = new Network(manager, new NetworkKey());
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
    void unsupportedRegistrationsFailWithoutChangingIndexes() {
        assertThrows(IllegalArgumentException.class, () -> network.onAdd(null, storage));
        assertThrows(IllegalArgumentException.class,
                () -> network.onAdd(new ChunkSource(null, new ChunkPos(0, 0)), storage));

        var unsupported = new iSource<Object>() {
            @Override public int hashCode() { return 1; }
            @Override public boolean equals(Object obj) { return obj == this; }
            @Override public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {}
            @Override public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {}
        };
        assertThrows(IllegalArgumentException.class, () -> network.onAdd(unsupported, storage));
        assertFalse(network.iterator().hasNext());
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
                network.storages(source).filter(s -> UwuResource.ITEM.equals(s.resourceId())).toList());
        assertEquals(List.of(fluidStorage),
                network.storages(source).filter(s -> UwuResource.FLUID.equals(s.resourceId())).toList());
        assertEquals(2, network.storages(source).count());

        network.onRemoved(source, itemStorage);
        assertTrue(network.storages(source).filter(s -> UwuResource.ITEM.equals(s.resourceId())).findAny().isEmpty());
        assertEquals(List.of(fluidStorage),
                network.storages(source).filter(s -> UwuResource.FLUID.equals(s.resourceId())).toList());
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
        assertFalse(oldChunk.equals(newChunk));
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

    private static final class Storage implements iUniStorage<Object> {
        private final ResourceLocation resourceId;

        private Storage() {
            this(UwuResource.ITEM);
        }

        private Storage(ResourceLocation resourceId) {
            this.resourceId = resourceId;
        }

        @Override
        public ResourceLocation resourceId() {
            return resourceId;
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
