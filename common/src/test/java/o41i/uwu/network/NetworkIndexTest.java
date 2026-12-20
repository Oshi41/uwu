package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.source.ItemStackSource;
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
        network.add(source, storage);
        var data = new CompoundTag();
        network.saveAdditional(data, null);

        var restored = new Network(manager, new NetworkKey());
        restored.loadAdditional(data, null);
        assertEquals(network.id(), restored.id());
        assertSame(restored, manager.fromName(network.id()));
        assertTrue(manager.fromSource(source).anyMatch(value -> value == restored));
        assertTrue(restored.getStorages(source).findAny().isEmpty());

        restored.remove(source);
        assertTrue(manager.fromSource(source).anyMatch(value -> value == network));
        network.remove(source, storage);
    }

    private static final class Storage implements iUniStorage<Object> {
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
