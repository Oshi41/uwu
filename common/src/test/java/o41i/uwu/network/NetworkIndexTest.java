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

        network.add(first, storage);
        network.add(second, storage);
        assertTrue(manager.fromSource(first).anyMatch(value -> value == network));
        assertTrue(manager.fromSource(chunk).anyMatch(value -> value == network));

        network.remove(first, storage);
        assertTrue(manager.fromSource(first).findAny().isEmpty());
        assertTrue(manager.fromSource(chunk).anyMatch(value -> value == network));

        network.remove(second, storage);
        assertTrue(manager.fromSource(chunk).findAny().isEmpty());
    }

    @Test
    void itemRegistrationsAreIndexedAndRemovedWithTheirNetworkNode() {
        var source = new ItemStackSource(new ItemStack(Items.STONE));
        network.add(source, storage);

        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        assertEquals(List.of(storage), network.getStorages(source).toList());

        network.remove(source, storage);
        assertTrue(manager.fromSource(source).findAny().isEmpty());
        assertTrue(network.getStorages(source).findAny().isEmpty());
    }

    @Test
    void managerKeepsSharedSourceUntilEveryNetworkRemovesIt() {
        var source = new BlockSource(null, new BlockPos(4, 64, 8));
        var other = new Network(manager, new NetworkKey(new ChunkPos(0, 0), 43));
        network.add(source, storage);
        other.add(source, storage);

        assertEquals(2, manager.fromSource(source).count());
        network.remove(source, storage);
        assertTrue(manager.fromSource(source).anyMatch(value -> value == other));
        other.remove(source, storage);
        assertTrue(manager.fromSource(source).findAny().isEmpty());
    }

    @Test
    void persistedSourcesRebuildManagerIndexesWithoutPersistingStorageHandles() {
        var source = new BlockSource(null, new BlockPos(-17, 64, 48));
        var chunk = new ChunkSource(null, new ChunkPos(-2, 3));
        network.add(source, storage);
        network.add(chunk);
        var data = new CompoundTag();
        network.saveAdditional(data, null);

        var restored = new Network(manager, new NetworkKey());
        restored.loadAdditional(data, null);
        assertEquals(network.id(), restored.id());
        assertSame(restored, manager.fromName(network.id()));
        assertTrue(manager.fromSource(source).anyMatch(value -> value == restored));
        assertTrue(manager.fromSource(chunk).anyMatch(value -> value == restored));
        assertTrue(restored.getStorages(source).findAny().isEmpty());

        restored.remove(source);
        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        network.remove(source, storage);
    }

    @Test
    void unsupportedRegistrationsFailWithoutChangingIndexes() {
        assertThrows(IllegalArgumentException.class, () -> network.add(null, storage));
        assertThrows(IllegalArgumentException.class,
                () -> network.add(new ChunkSource(null, new ChunkPos(0, 0)), storage));

        var unsupported = new iSource<Object>() {
            @Override public int hashCode() { return 1; }
            @Override public boolean equals(Object obj) { return obj == this; }
            @Override public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {}
            @Override public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {}
        };
        assertThrows(IllegalArgumentException.class, () -> network.add(unsupported, storage));
        assertTrue(network.getAllNodes().findAny().isEmpty());
    }

    @Test
    void partialStorageRemovalKeepsTheSourceAndOtherHandles() {
        var source = new BlockSource(null, new BlockPos(4, 64, 8));
        var second = new Storage();
        network.add(source, storage);
        network.add(source, second);

        network.remove(source, storage);

        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        assertEquals(List.of(second), network.getStorages(source).toList());
        network.remove(source);
        assertTrue(manager.fromSource(source).findAny().isEmpty());
    }

    @Test
    void oneSourceSupportsMultipleResourceStorages() {
        var source = new BlockSource(null, new BlockPos(4, 64, 8));
        var itemStorage = new Storage(UwuResource.ITEM);
        var fluidStorage = new Storage(UwuResource.FLUID);

        network.add(source, itemStorage, fluidStorage);

        assertEquals(List.of(itemStorage),
                network.getStorages(source, UwuResource.ITEM).toList());
        assertEquals(List.of(fluidStorage),
                network.getStorages(source, UwuResource.FLUID).toList());
        assertEquals(2, network.getStorages(source).count());

        network.remove(source, itemStorage);
        assertTrue(network.getStorages(source, UwuResource.ITEM).findAny().isEmpty());
        assertEquals(List.of(fluidStorage),
                network.getStorages(source, UwuResource.FLUID).toList());
    }

    @Test
    void movingEntityRefreshesItsSourceAndChunkIndexes() {
        var entity = new ItemEntity(EntityType.ITEM, null);
        entity.setPos(12, 64, 4);
        var source = new EntitySource<>(entity);
        network.add(source, storage);

        var oldChunk = new ChunkSource(null, entity.chunkPosition());
        assertTrue(manager.fromSource(oldChunk).anyMatch(value -> value == network));

        entity.setPos(256, 64, 4);
        network.update(source);

        var newChunk = new ChunkSource(null, entity.chunkPosition());
        assertFalse(oldChunk.equals(newChunk));
        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        assertTrue(manager.fromSource(newChunk).anyMatch(value -> value == network));
        assertTrue(manager.fromSource(oldChunk).findAny().isEmpty());
    }

    @Test
    void publicCollectionViewsCannotBeMutated() {
        var source = new BlockSource(null, new BlockPos(4, 64, 8));
        network.add(source, storage);

        assertThrows(UnsupportedOperationException.class, () -> network.dirty().clear());
        assertThrows(UnsupportedOperationException.class, () -> network.getAllNodes().toList().clear());
        assertThrows(UnsupportedOperationException.class, () -> network.getStorages(source).toList().clear());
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
