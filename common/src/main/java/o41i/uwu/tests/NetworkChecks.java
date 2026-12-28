package o41i.uwu.tests;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.source.EntitySource;
import o41i.uwu.api.source.ItemStackSource;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.item.WireProbeItem;
import o41i.uwu.network.ServerNetworkManager;
import o41i.uwu.network.WireRoutes;
import o41i.uwu.wire.WireBlock;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class NetworkChecks {
    private NetworkChecks() {}

    public static void sources(GameTestHelper test) {
        var level = test.getLevel();
        var manager = ServerNetworkManager.create(level);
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
        var manager = ServerNetworkManager.create(level);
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

        var barrel = new BlockSource(level, center.west().above().west());
        var contact = new BlockSource(level, center.west(2));
        level.setBlockAndUpdate(center.west(2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(center.west(2).above(), Blocks.BARREL.defaultBlockState());
        test.assertTrue(east.storages(contact).count() == 1 && east.storages(barrel).count() == 0,
                "Only the directly connected barrel should be available");
        var other = new BlockSource(level, center.east(2).below());
        level.setBlockAndUpdate(center.east(2).below(), Blocks.BARREL.defaultBlockState());
        var routes = east.routes();
        test.assertTrue(routes == east.routes() && routes.network().equals(east.id())
                        && routes.from(contact).anyMatch(route -> route.to().source().equals(other)),
                "Connected barrels did not have a cached route");
        test.assertTrue(east.recalculateRoutes() != routes && east.routes().all().toList().equals(routes.all().toList()),
                "Explicit recalculation changed route order");
        level.removeBlock(center, false);
        var left = manager.fromSource(restoredWire).findFirst().orElseThrow();
        var top = manager.fromSource(new BlockSource(level, center.north())).findFirst().orElseThrow();
        var right = manager.fromSource(new BlockSource(level, center.east())).findFirst().orElseThrow();
        test.assertTrue(Set.of(left.id(), top.id(), right.id()).size() == 3,
                "Breaking the bridge did not produce three distinct network keys");
        test.assertTrue(left.storages(contact).count() == 1 && manager.fromSource(contact).toList().equals(List.of(left)),
                "The barrel stayed accessible across the broken bridge");
        test.assertTrue(left.routes().from(contact).findAny().isEmpty() && right.routes().from(other).findAny().isEmpty(),
                "Cached routes survived a split");
        level.setBlockAndUpdate(center, Blocks.BARREL.defaultBlockState());
        var shared = new BlockSource(level, center);
        test.assertTrue(manager.fromSource(shared).count() == 4,
                "The shared barrel should attach independently to all four arms");
        test.assertTrue(left.routes().from(contact).count() == 1
                        && left.routes().from(contact).allMatch(route -> route.to().source().equals(shared)),
                "A shared terminal routed across disconnected networks");
        level.removeBlock(center, false);
        test.assertTrue(left.routes().from(contact).findAny().isEmpty(), "Removed storage retained a route");
        test.assertTrue(manager.fromSource(shared).findAny().isEmpty(), "Removed barrel remained indexed");
        level.setBlockAndUpdate(center, floor);
        test.assertTrue(manager.fromSource(restoredWire).toList().equals(
                        manager.fromSource(new BlockSource(level, center.east())).toList()),
                "Repairing the bridge did not reunite both sides");
        var repaired = manager.fromSource(restoredWire).findFirst().orElseThrow();
        test.assertTrue(repaired.routes().from(contact).anyMatch(route -> route.to().source().equals(other)),
                "Repaired bridge did not restore the route");
        level.removeBlock(center.west().below(), false);
        test.assertTrue(manager.fromSource(contact).findAny().isEmpty(),
                "Breaking a support left its isolated inventory accessible");
        test.succeed();
    }

    public static void chunks(GameTestHelper test) {
        var level = test.getLevel();
        var manager = ServerNetworkManager.create(level);
        var origin = test.absolutePos(new BlockPos(1, 16, 1));
        var chunk = new ChunkPos(origin);
        // Keep the U-shaped bridge above the test structures and straddle a real chunk edge.
        var start = new BlockPos(chunk.getMaxBlockX(), origin.getY(), chunk.getMinBlockZ() + 6);
        var end = start.south(2);
        var bridge = start.east().south();
        var remote = new ChunkPos(bridge);
        var path = List.of(start, start.east(), bridge, end.east(), end);
        var barrel = bridge.east();
        var local = new BlockSource(level, start.west());
        var farEnd = new BlockSource(level, end.west());
        var first = new BlockSource(level, start);
        var last = new BlockSource(level, end);
        var storage = new BlockSource(level, barrel);
        var floor = UwuModCommon.WireBlock.get().defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        for (var pos : path)
            test.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.below()), "Chunk test area occupied");
        test.assertTrue(level.isEmptyBlock(barrel) && level.isEmptyBlock(start.west()) && level.isEmptyBlock(end.west()),
                "Chunk test barrel area occupied");
        try {
            for (var pos : path) {
                level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos, floor);
            }
            level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(start.west(), Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(end.west(), Blocks.BARREL.defaultBlockState());
            var original = manager.fromSource(first).findFirst().orElseThrow();
            test.assertTrue(original.storages(storage).count() == 1, "Missing remote inventory");
            test.assertTrue(original.routes().from(local).count() == 2, "Missing cross-chunk routes");
            manager.onChunkUnloaded(remote);
            try {
                var localNetwork = manager.fromSource(local).findFirst().orElseThrow();
                test.assertTrue(localNetwork.routes().from(local).findAny().isEmpty()
                                && manager.fromSource(farEnd).findFirst().orElseThrow().routes().from(farEnd).findAny().isEmpty(),
                        "Loaded terminals routed through the unloaded bridge");
                test.assertTrue(original.storages(storage).findAny().isEmpty(), "Remote handle survived unload");
                test.assertTrue(manager.fromSource(first).findFirst().orElseThrow() !=
                        manager.fromSource(last).findFirst().orElseThrow(), "Unloaded bridge still connects its ends");
            } finally {
                manager.onChunkLoaded(remote);
            }
            var restored = manager.fromSource(first).findFirst().orElseThrow();
            test.assertTrue(restored.routes().from(local).count() == 2, "Reload did not restore cross-chunk routes");
            test.assertTrue(manager.fromSource(last).toList().equals(List.of(restored))
                            && restored.storages(storage).count() == 1, "Reload did not restore bridge and inventory");
        } finally {
            level.removeBlock(start.west(), false);
            level.removeBlock(end.west(), false);
            level.removeBlock(barrel, false);
            for (var pos : path) {
                level.removeBlock(pos, false);
                level.removeBlock(pos.below(), false);
            }
        }
        test.succeed();
    }

    public static void lifecycle(GameTestHelper test) {
        var level = test.getLevel();
        var manager = ServerNetworkManager.create(level);
        var wirePos = test.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(wirePos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wirePos.west(), Blocks.STONE.defaultBlockState());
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

        level.setBlockAndUpdate(wirePos.above(), Blocks.STONE.defaultBlockState());
        var joined = wireState.setValue(MultifaceBlock.getFaceProperty(Direction.UP), true);
        level.setBlockAndUpdate(wirePos, joined);
        test.assertTrue(manager.fromSource(source).count() == 1, "The side face did not join floor and ceiling");
        level.removeBlock(wirePos.west(), false);
        test.assertTrue(manager.fromSource(source).count() == 2,
                "Opposite faces stayed connected after losing the side support");
        var supportHit = new BlockHitResult(Vec3.atCenterOf(wirePos.below()), Direction.UP, wirePos.below(), false);
        var support = new UseOnContext(player, InteractionHand.MAIN_HAND, supportHit);
        test.assertTrue(!UwuModCommon.WireProbe.get().useOn(support).consumesAction(),
                "Probing an unrelated support selected a nearby wire");
        var selected = new HashSet<WireRoutes.Track>();
        var floorHit = new BlockHitResult(wirePos.getCenter().add(0, -0.44, 0), Direction.UP, wirePos, false);
        var ceilingHit = new BlockHitResult(wirePos.getCenter().add(0, 0.44, 0), Direction.DOWN, wirePos, false);
        var floor = WireProbeItem.clickedTrack(new UseOnContext(player, InteractionHand.MAIN_HAND, floorHit));
        var ceiling = WireProbeItem.clickedTrack(new UseOnContext(player, InteractionHand.MAIN_HAND, ceilingHit));
        test.assertTrue(new WireRoutes.Track(wirePos, Direction.DOWN).equals(floor)
                        && new WireRoutes.Track(wirePos, Direction.UP).equals(ceiling),
                "Probe did not select the clicked wire face");
        var lower = manager.fromWire(wirePos, floor.face());
        var upper = manager.fromWire(wirePos, ceiling.face());
        test.assertTrue(lower != null && upper != null && lower != upper,
                "The probe reported the same network for opposite faces");
        WireRoutes.visitConnected(level, wire, floor, selected::add);
        test.assertTrue(selected.equals(Set.of(floor)), "Probe traversal included the disconnected ceiling face");
        level.setBlockAndUpdate(wirePos.west(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wirePos, joined);
        WireRoutes.visitConnected(level, wire, floor, selected::add);
        test.assertTrue(selected.size() == 3, "Probe traversal missed reconnected faces");
        test.assertTrue(manager.fromSource(source).count() == 1, "Restoring the side face left duplicate networks");

        var farWirePos = wirePos.east();
        level.setBlockAndUpdate(farWirePos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(farWirePos,
                wire.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true));
        var bounded = new HashSet<WireRoutes.Track>();
        WireRoutes.visitConnectedWithinRange(level, wire, floor, wirePos.getCenter(), 0.75, bounded::add);
        test.assertTrue(!bounded.isEmpty() && bounded.stream().allMatch(track -> track.pos().equals(wirePos)),
                "Probe traversal included wire parts outside the configured range");
        level.removeBlock(farWirePos, false);
        level.removeBlock(farWirePos.below(), false);

        var active = manager.fromSource(source).findFirst().orElseThrow();
        var terminal = new BlockSource(level, wirePos.south());
        var custom = new Probe();
        var moving = new ItemEntity(level, wirePos.getX() + 0.5, wirePos.getY() + 0.5, wirePos.getZ() + 0.5,
                new ItemStack(Items.STONE));
        level.addFreshEntity(moving);
        var mobile = new EntitySource<>(moving);
        active.onAdd(mobile, null);
        test.assertTrue(active.routes().all().findAny().isEmpty(), "Lone entity routed to itself");
        active.onAdd(terminal, custom);
        test.assertTrue(active.routes().from(custom).count() == 1, "Added handle did not reach entity");
        moving.setPos(moving.getX() + 4, moving.getY(), moving.getZ());
        test.assertTrue(active.routes().from(custom).findAny().isEmpty(), "Entity motion left a stale route");
        moving.setPos(moving.getX() - 4, moving.getY(), moving.getZ());
        test.assertTrue(active.routes().from(mobile).count() == 1, "Returning entity did not restore its route");
        active.onRemoved(terminal, custom);
        test.assertTrue(active.routes().all().findAny().isEmpty(), "Removed handle left a stale route");
        active.onRemoved(mobile, null);
        moving.discard();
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
        public o41i.uwu.api.transfer.iWireResource<Object> resource() {
            return new o41i.uwu.api.transfer.iWireResource<>() {
                @Override
                public ResourceLocation id() {
                    return UwuModCommon.rc("item");
                }

                @Override
                public int color() {
                    return 0xE60B4F3A;
                }

                @Override
                public iUniStorage<Object> create(o41i.uwu.api.source.iSource<?> source) {
                    return null;
                }
            };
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
