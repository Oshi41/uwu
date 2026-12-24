package o41i.uwu.tests;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameType;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.source.EntitySource;
import o41i.uwu.api.source.ItemStackSource;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.network.NetworkManager;
import o41i.uwu.network.WireRoutes;
import o41i.uwu.wire.WireBlock;

import java.util.List;
import java.util.Set;

public final class NetworkChecks {
    private NetworkChecks() {}

    public static void sources(GameTestHelper test) {
        var level = test.getLevel();
        var manager = NetworkManager.create(level);
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        var itemResource = UwuModCommon.WireResourcesRegistry.get(UwuModCommon.rc("item"));
        test.assertTrue(itemResource != null && itemResource == UwuModCommon.ItemResource.get(),
                "The item wire resource was not registered");

        var itemStackSource = new ItemStackSource(new ItemStack(Items.STONE, 3));
        var itemStorage = UwuModCommon.ItemResource.get().create(itemStackSource);
        test.assertTrue(itemStorage != null && itemStorage.stacks().stream().mapToLong(iUniStack::amount).sum() == 3,
                "The item resource did not expose an ItemStack source");
        test.assertTrue(UwuModCommon.wireStorages(itemStackSource).findAny().isPresent(),
                "The resource registry did not resolve an ItemStack source");

        var itemEntity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                new ItemStack(Items.STONE, 2));
        level.addFreshEntity(itemEntity);
        var entityStorage = UwuModCommon.wireStorages(new EntitySource<>(itemEntity)).findFirst().orElse(null);
        test.assertTrue(entityStorage != null && entityStorage.stacks().stream().mapToLong(iUniStack::amount).sum() == 2,
                "The item resource did not expose an Entity source");

        var chunk = new ChunkSource(level, new ChunkPos(pos));
        var existingNetworks = manager.fromSource(chunk).toList();
        var source = new BlockSource(level, pos);
        var blockStorage = UwuModCommon.wireStorages(source).findFirst().orElse(null);
        test.assertTrue(blockStorage != null, "The item resource did not expose a block inventory");
        var destination = new BlockSource(level, pos.above());
        var network = manager.create(pos);
        var first = new Probe();
        var second = new Probe();
        var remoteSource = new BlockSource(level, pos.offset(16, 0, 0));
        var remoteStorage = new Probe();
        var remoteChunk = remoteSource.asChunkSource();

        network.onAdd(chunk, null);
        network.onAdd(source, first);
        network.onAdd(destination, second);
        network.onAdd(remoteSource, remoteStorage);
        var itemEndpoint = new ItemStackSource(new ItemStack(Items.DIAMOND, 1));
        network.onAdd(itemEndpoint, null);
        test.assertTrue(network.storages(itemEndpoint).findAny().isPresent(),
                "Adding an item source did not use the resource registry");
        test.assertTrue(manager.fromSource(chunk).anyMatch(value -> value == network),
                "Network missing from its explicitly registered chunk");
        test.assertTrue(manager.fromSource(source).anyMatch(value -> value == network),
                "Network missing from its block source");
        test.assertTrue(network.storages(destination).anyMatch(value -> value == second),
                "Destination storage was not registered");

        var wirePos = pos.east();
        level.setBlockAndUpdate(wirePos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wirePos.north(), Blocks.STONE.defaultBlockState());
        var wire = (WireBlock) UwuModCommon.WireBlock.get();
        var wireState = wire.defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true)
                .setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true)
                .setValue(MultifaceBlock.getFaceProperty(Direction.NORTH), true);
        level.setBlockAndUpdate(wirePos, wireState);
        var wireSource = new BlockSource(level, wirePos);
        test.assertTrue(manager.fromSource(wireSource).anyMatch(value -> value == network),
                "A wire next to an inventory must join the inventory's network");
        test.assertTrue(manager.fromSource(chunk).count() == existingNetworks.size() + 1,
                "A connected wire must not create another network");

        var adjacentInventoryPos = wirePos.below();
        level.setBlockAndUpdate(adjacentInventoryPos, Blocks.BARREL.defaultBlockState());
        var adjacentInventory = new BlockSource(level, adjacentInventoryPos);
        test.assertTrue(manager.fromSource(adjacentInventory).anyMatch(value -> value == network),
                "An inventory placed next to a wire must join its network");

        var neighbourInventoryPos = wirePos.north();
        level.setBlockAndUpdate(neighbourInventoryPos, Blocks.CHEST.defaultBlockState());
        var neighbourInventory = new BlockSource(level, neighbourInventoryPos);
        test.assertTrue(manager.fromSource(neighbourInventory).anyMatch(value -> value == network),
                "An inventory placed on an existing wire face must join its network");
        var wireContacts = WireRoutes.contactPositions(level, Set.of(wirePos), wire);
        test.assertTrue(wireContacts.contains(adjacentInventoryPos)
                        && wireContacts.contains(neighbourInventoryPos)
                        && UwuModCommon.wireStorages(adjacentInventory).findAny().isPresent()
                        && UwuModCommon.wireStorages(neighbourInventory).findAny().isPresent(),
                "Connected inventories were not available as wire outline endpoints");

        network.onRemoved(source, first);
        test.assertTrue(manager.fromSource(source).anyMatch(value -> value == network),
                "Removing an explicit storage removed the discovered inventory");
        test.assertTrue(network.storages(source).noneMatch(value -> value == first),
                "Removed storage is still registered");
        var handles = network.storages(source).toList();
        test.assertTrue(handles.size() == 1, "Repeated updates duplicated the detected storage");
        network.onAdd(source, handles.getFirst());
        test.assertTrue(network.storages(source).count() == 1,
                "Supplying an already discovered handle duplicated it");
        network.onNeighbourChanged(wireSource, source, false);
        test.assertTrue(network.storages(source).anyMatch(handle -> handle == handles.getFirst()),
                "Refreshing the inventory dropped a manually retained handle");
        network.onUnload(chunk);
        test.assertTrue(network.storages(source).findAny().isEmpty(),
                "Unloading the chunk retained a live storage");
        test.assertTrue(manager.fromSource(chunk).anyMatch(value -> value == network)
                        && manager.fromSource(source).anyMatch(value -> value == network),
                "Unloading the chunk removed its persistent network sources");
        test.assertTrue(network.storages(remoteSource).anyMatch(storage -> storage == remoteStorage)
                        && manager.fromSource(remoteChunk).anyMatch(value -> value == network),
                "Unloading one chunk cleared storage handles from another chunk");
        network.onLoad(chunk);
        test.assertTrue(network.storages(source).count() == 1,
                "Loading the chunk did not rediscover its inventory");

        var saved = new CompoundTag();
        network.saveAdditional(saved, level.registryAccess());
        network.loadAdditional(saved, level.registryAccess());
        test.assertTrue(network.storages(source).count() == 1,
                "Restoring the network did not rediscover the loaded inventory");
        test.assertTrue(network.storages(itemEndpoint).count() == 1,
                "Restoring the network lost the item stack source");
        test.assertTrue(manager.fromSource(wireSource).anyMatch(value -> value == network),
                "Restoring the network lost a wire without storage");
        network.onRemoved(source, null);
        test.assertTrue(manager.fromSource(source).findAny().isEmpty(),
                "Removed block source is still indexed");
        network.onRemoved(destination, null);
        network.onRemoved(itemEndpoint, null);
        network.onRemoved(wireSource, null);
        network.onRemoved(adjacentInventory, null);
        network.onRemoved(neighbourInventory, null);
        network.onRemoved(chunk, null);
        test.assertTrue(manager.fromSource(chunk).noneMatch(value -> value == network),
                "Removed chunk is still indexed");
        test.succeed();
    }

    public static void merge(GameTestHelper test) {
        var level = test.getLevel();
        var manager = NetworkManager.create(level);
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var wire = UwuModCommon.WireBlock.get().defaultBlockState();
        var floor = wire.setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        var arms = List.of(center.west(), center.north(), center.east(), center.east(2));
        for (var pos : arms) {
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos, floor);
        }
        var east = manager.fromSource(new BlockSource(level, center.east())).findFirst().orElseThrow();
        var west = manager.fromSource(new BlockSource(level, center.west())).findFirst().orElseThrow();
        var north = manager.fromSource(new BlockSource(level, center.north())).findFirst().orElseThrow();
        test.assertTrue(east != west && east != north && west != north, "Runs joined before the bridge was placed");

        var ceiling = new BlockSource(level, center.south());
        level.setBlockAndUpdate(center.south().above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(center.south(), wire.setValue(MultifaceBlock.getFaceProperty(Direction.UP), true));
        level.setBlockAndUpdate(center.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(center, floor);

        test.assertTrue(manager.fromSource(new BlockSource(level, center)).toList().equals(List.of(east)),
                "The bridge did not join the largest same-tick network");
        for (var pos : arms) {
            test.assertTrue(manager.fromSource(new BlockSource(level, pos)).toList().equals(List.of(east)),
                    "A connected arm retained another network");
        }
        test.assertTrue(!west.iterator().hasNext() && !north.iterator().hasNext(), "Absorbed networks retained nodes");
        test.assertTrue(manager.fromSource(ceiling).noneMatch(network -> network == east),
                "The bridge joined a disconnected ceiling wire");

        var restoredWire = new BlockSource(level, arms.getFirst());
        east.onRemoved(restoredWire, null);
        test.assertTrue(manager.fromSource(restoredWire).findAny().isEmpty(),
                "Test setup did not remove the indexed wire source");
        manager.onChunkLoaded(new ChunkPos(arms.getFirst()));
        test.assertTrue(manager.fromSource(restoredWire).toList().equals(List.of(east)),
                "Chunk loading did not restore and merge a touching wire source");
        test.succeed();
    }

    public static void lifecycle(GameTestHelper test) {
        var level = test.getLevel();
        var manager = NetworkManager.create(level);
        var wirePos = test.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(wirePos.below(), Blocks.STONE.defaultBlockState());
        var wire = (WireBlock) UwuModCommon.WireBlock.get();
        var wireState = wire.defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true)
                .setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true);
        level.setBlockAndUpdate(wirePos, wireState);

        var source = new BlockSource(level, wirePos);
        var network = manager.fromSource(source).findFirst().orElse(null);
        test.assertTrue(network != null,
                "Wire block creation did not register the block source");

        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UwuModCommon.WireProbe.get()));
        var hit = new BlockHitResult(Vec3.atCenterOf(wirePos), Direction.UP, wirePos, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        test.assertTrue(UwuModCommon.WireProbe.get().useOn(context).consumesAction(),
                "Wire Probe did not consume right-click");

        var changedState = wireState.setValue(MultifaceBlock.getFaceProperty(Direction.WEST), false);
        level.setBlockAndUpdate(wirePos, changedState);
        test.assertTrue(manager.fromSource(source).anyMatch(value -> value == network),
                "Changing one wire face removed the wire block source");

        level.removeBlock(wirePos, false);
        test.assertTrue(manager.fromSource(source).findAny().isEmpty(),
                "Wire block removal did not unregister the block source");

        var entity = new ItemEntity(level, wirePos.getX() + 0.5, wirePos.getY() + 0.5, wirePos.getZ() + 0.5,
                new ItemStack(Items.STONE, 1));
        level.addFreshEntity(entity);
        var entitySource = new EntitySource<>(entity);
        network.onAdd(entitySource, null);
        entity.setPos(wirePos.getX() + 8.5, wirePos.getY() + 0.5, wirePos.getZ() + 0.5);
        network.onAdd(entitySource, null);
        test.assertTrue(manager.fromSource(entitySource).anyMatch(value -> value == network),
                "Entity movement removed or missed the entity source");

        network.onRemoved(entitySource, null);
        test.succeed();
    }

    private static final class Probe implements iUniStorage<Object> {
        @Override
        public ResourceLocation resourceId() {
            return UwuModCommon.rc("item");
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
