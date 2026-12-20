package o41i.uwu.tests;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.*;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.network.WireNetwork;
import o41i.uwu.network.WireNetworkManager;

import java.util.List;
import java.util.Set;

public final class NetworkChecks {
    private NetworkChecks() {}

    public static void sources(GameTestHelper test) {
        var level = test.getLevel();
        var manager = WireNetworkManager.get(level.getServer());
        var first = WireNetwork.get(level, "test_first");
        var second = WireNetwork.get(level, "test_second");
        var storage = new Probe();
        var destination = new Probe();
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        var block = new BlockSource(level, pos);
        var above = new BlockSource(level, pos.above());
        var far = new BlockSource(level, pos.east(2));
        var farChunk = new ChunkSource(level, pos.east(2));
        var chunk = new ChunkSource(level, pos);
        var player = new EntitySource<>(test.makeMockPlayer(GameType.SURVIVAL));
        var stack = new ItemStack(Items.STONE, 32);
        var single = new ItemStackSource(new ItemStack(Items.STONE));
        try {
            test.assertTrue(first == WireNetwork.get(level, "test_first"), "Saved network identity changed");
            first.add(block, storage);
            first.add(above, storage);
            test.assertTrue(!first.add(block, storage), "Duplicate block membership");
            test.assertTrue(manager.from(chunk).equals(Set.of(first)), "Expected one network in chunk");
            second.add(chunk);
            test.assertTrue(manager.from(block).equals(Set.of(first)), "Chunk membership leaked into block lookup");
            first.remove(block);
            test.assertTrue(manager.from(chunk).size() == 2, "Removed a chunk with remaining nodes");
            first.remove(above);
            test.assertTrue(manager.from(chunk).equals(Set.of(second)), "Stale block membership");

            first.add(chunk);
            first.add(farChunk);
            first.add(block, storage);
            first.add(far, destination);
            var bridge = pos.east();
            level.setBlockAndUpdate(bridge.below(), Blocks.STONE.defaultBlockState());
            var wire = UwuModCommon.WireBlock.get().defaultBlockState()
                    .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
            level.setBlockAndUpdate(bridge, wire);
            test.assertTrue(manager.connections().containsEntry(storage, destination), "Wire placement missed");
            manager.chunkChanged(chunk, false);
            test.assertTrue(manager.savedIn(chunk).containsAll(Set.of(first, second)), "Lost saved chunk membership");
            test.assertTrue(!manager.connections().containsEntry(storage, destination), "Unloaded chunk still routed");
            manager.chunkChanged(chunk, true);
            test.assertTrue(first.is(chunk) && second.is(chunk), "Chunk did not reactivate");
            first.add(block, storage);
            first.add(far, destination);
            test.assertTrue(manager.connections().containsEntry(storage, destination), "Route missing after reload");
            level.removeBlock(bridge, false);
            test.assertTrue(!manager.connections().containsEntry(storage, destination), "Removed wire still connected");

            first.add(player, storage);
            player.owner().setPos(20, 64, 20);
            test.assertTrue(manager.from(new EntitySource<>(player.owner())).contains(first), "Lost moving entity");

            first.add(new ItemStackSource(stack), storage);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Named stone"));
            test.assertTrue(manager.from(new ItemStackSource(stack)).isEmpty(), "Stack components ignored");
            second.add(single, storage);
            test.assertTrue(manager.from(single).size() == 2, "Count or mutation changed the stored stack key");
            first.remove(single);
            test.assertTrue(manager.items().containsEntry(single, storage), "Removed shared storage");
        } finally {
            first.remove(block);
            first.remove(above);
            first.remove(far);
            first.forgetChunk(farChunk);
            first.forgetChunk(chunk);
            first.remove(player);
            first.remove(single);
            second.remove(single);
            second.forgetChunk(chunk);
        }
        test.assertTrue(manager.from(storage).isEmpty(), "Storage cleanup left stale entries");
        test.succeed();
    }

    private static final class Probe implements iUniStorage<Object> {
        public List<iUniStack<Object>> stacks() { return List.of(); }
        public iTransferResult<Object> extract(List<iUniStack<Object>> stacks, boolean simulate) { throw new AssertionError(); }
        public iTransferResult<Object> insert(List<iUniStack<Object>> stacks, boolean simulate) { throw new AssertionError(); }
    }
}
