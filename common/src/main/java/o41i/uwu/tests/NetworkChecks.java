package o41i.uwu.tests;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.gametest.framework.GameTestHelper;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.network.NetworkManager;

import java.util.List;

public final class NetworkChecks {
    private NetworkChecks() {}

    public static void sources(GameTestHelper test) {
        var level = test.getLevel();
        var manager = NetworkManager.create(level);
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        var chunk = new ChunkSource(level, new ChunkPos(pos));
        var source = new BlockSource(level, pos);
        var destination = new BlockSource(level, pos.above());
        var network = manager.create(new ChunkPos(pos));
        var first = new Probe();
        var second = new Probe();

        network.add(chunk);
        network.add(source, first);
        network.add(destination, second);
        test.assertTrue(manager.fromSource(chunk).anyMatch(value -> value == network),
                "Network missing from its explicitly registered chunk");
        test.assertTrue(manager.fromSource(source).anyMatch(value -> value == network),
                "Network missing from its block source");
        test.assertTrue(network.getConnections(first).anyMatch(value -> value == second),
                "Registered storages are not connected");

        network.remove(source, first);
        test.assertTrue(manager.fromSource(source).findAny().isEmpty(),
                "Removed block source is still indexed");
        test.assertTrue(network.getConnections(first).findAny().isEmpty(),
                "Removed storage still has network connections");
        network.remove(destination, second);
        network.remove(chunk);
        test.assertTrue(manager.fromSource(chunk).findAny().isEmpty(),
                "Removed chunk is still indexed");
        test.succeed();
    }

    private static final class Probe implements iUniStorage<Object> {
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
