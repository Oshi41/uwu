package o41i.uwu.tests;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.wire.iWireBlock;
import o41i.uwu.api.wire.iWireBlockEntity;
import o41i.uwu.network.ServerNetworkManager;
import o41i.uwu.wire.WireBlock;
import o41i.uwu.wire.WireConnector;
import o41i.uwu.wire.WireShape;

import java.util.HashSet;
import java.util.Set;

/** Shared server-side GameTest scenarios for all three loaders. */
public final class WireChecks {
    private WireChecks() {}

    public static void creativeTab(GameTestHelper test) {
        var level = test.getLevel();
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(UwuModCommon.rc("uwu"));
        test.assertTrue(tab != null, "Missing uWu creative tab");
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), false, level.registryAccess()));
        var item = UwuModCommon.ItemWire.get();
        test.assertTrue(tab.getIconItem().is(item), "Expected Item Wire as the tab icon");
        test.assertTrue(tab.getDisplayItems().stream().anyMatch(stack -> stack.is(item)), "Item Wire missing from tab");
        var fluidWire = UwuModCommon.FluidWire.get();
        test.assertTrue(fluidWire != null && BuiltInRegistries.ITEM.get(UwuModCommon.rc("fluid_wire")) == fluidWire,
                "Fluid Wire was not registered");
        test.assertTrue(tab.getDisplayItems().stream().anyMatch(stack -> stack.is(fluidWire)),
                "Fluid Wire missing from tab");
        var probe = UwuModCommon.WireProbe.get();
        test.assertTrue(probe != null, "Missing Wire Probe item");
        test.assertTrue(tab.getDisplayItems().stream().anyMatch(stack -> stack.is(probe)),
                "Wire Probe missing from tab");
        test.succeed();
    }

    public static void placement(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        var manager = ServerNetworkManager.create(level);
        var chunk = new ChunkSource(level, new ChunkPos(pos));
        var existingNetworks = manager.fromSource(chunk).toList();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var item = (BlockItem) BuiltInRegistries.ITEM.get(UwuModCommon.rc("item_wire"));
        var stack = new ItemStack(item, 7);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);

        for (Direction side : Direction.values()) {
            BlockPos support = pos.relative(side);
            level.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
            var hit = new BlockHitResult(Vec3.atCenterOf(support), side.getOpposite(), support, false);
            var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
            test.assertTrue(item.place(context).consumesAction(), "Cannot place on " + side);
            test.assertTrue(MultifaceBlock.hasFace(level.getBlockState(pos), side), "Missing face " + side);
            var duplicate = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
            test.assertTrue(!item.place(duplicate).consumesAction(), "Duplicate on " + side);
        }

        test.assertTrue(stack.getCount() == 1, "Placement must cost exactly one item per face");
        var networks = manager.fromSource(chunk).filter(network -> !existingNetworks.contains(network)).toList();
        test.assertTrue(networks.size() == 1, "Placing the first wire must create one network for its chunk");
        test.assertTrue(manager.fromSource(new BlockSource(level, pos)).anyMatch(network -> network == networks.get(0)),
                "The first wire network was not registered with its manager");
        var entity = level.getBlockEntity(pos);
        test.assertTrue(iWireBlock.is(entity), "Missing wire block entity");
        var wireType = UwuModCommon.WireBlockEntity;
        iRef<?> baseRef = UwuModCommon.BlockEntity.ref(wireType.fullId());
        test.assertTrue(baseRef == wireType,
                "The typed and base references must share registration state");
        test.assertTrue(entity.getType() == wireType.get(), "Unexpected wire block entity type");
        level.removeBlock(pos.below(), false);
        var state = level.getBlockState(pos);
        test.assertTrue(level.getBlockEntity(pos) == entity, "Partial removal replaced the block entity");
        test.assertTrue(MultifaceBlock.availableFaces(state).size() == 5 && !MultifaceBlock.hasFace(state, Direction.DOWN),
                "Only the unsupported face should detach");
        test.assertTrue(drops(test, pos, item) == 1, "Expected one detached wire");
        level.destroyBlock(pos, true);
        test.assertTrue(drops(test, pos, item) == 6, "Breaking a bundle must recover all remaining wires");

        test.assertTrue(UwuModCommon.FluidWire.get() instanceof BlockItem, "Fluid Wire must be placeable");
        var fluidItem = (BlockItem) UwuModCommon.FluidWire.get();
        var fluidStack = new ItemStack(fluidItem, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, fluidStack);
        for (Direction side : new Direction[]{Direction.DOWN, Direction.UP}) {
            var support = pos.relative(side);
            level.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
            var hit = new BlockHitResult(Vec3.atCenterOf(support), side.getOpposite(), support, false);
            var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, fluidStack, hit);
            test.assertTrue(fluidItem.place(context).consumesAction(), "Cannot place Fluid Wire on " + side);
            test.assertTrue(MultifaceBlock.hasFace(level.getBlockState(pos), side), "Missing Fluid Wire face " + side);
            test.assertTrue(level.getBlockEntity(pos) instanceof iWireBlockEntity faces
                            && faces.hasWire(UwuModCommon.FluidResource.id(), side),
                    "Placed Fluid Wire lost its resource identity on " + side);
        }
        test.assertTrue(fluidStack.getCount() == 1, "Fluid Wire placement must consume one item per face");
        test.assertTrue(UwuModCommon.WireBlock.get().asItem() == item, "Fluid Wire replaced the canonical block item");
        var itemStack = new ItemStack(item, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, itemStack);
        var support = pos.below();
        var hit = new BlockHitResult(Vec3.atCenterOf(support), Direction.UP, support, false);
        test.assertTrue(item.place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, itemStack, hit)).consumesAction(),
                "Cannot add Item Wire to an occupied Fluid Wire face");
        var bundleEntity = level.getBlockEntity(pos);
        var bundle = (iWireBlockEntity) bundleEntity;
        test.assertTrue(bundle.hasWire(UwuModCommon.FluidResource.id(), Direction.DOWN)
                        && bundle.hasWire(UwuModCommon.ItemResource.id(), Direction.DOWN),
                "Overlapping wires must retain both resource types");
        var saved = bundleEntity.saveWithoutMetadata(level.registryAccess()).getCompound("wires");
        test.assertTrue(saved.getInt(UwuModCommon.ItemResource.id().toString()) == (1 << Direction.DOWN.ordinal())
                        && saved.getInt(UwuModCommon.FluidResource.id().toString())
                        == ((1 << Direction.DOWN.ordinal()) | (1 << Direction.UP.ordinal())),
                "Saved bundle must retain each resource and face");
        player.setShiftKeyDown(true);
        var wireHit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, -0.45, 0), Direction.UP, pos, false);
        test.assertTrue(item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, wireHit)).consumesAction(),
                "Cannot remove Item Wire from the bundle");
        test.assertTrue(level.getBlockEntity(pos) == bundleEntity && !bundle.hasWire(UwuModCommon.ItemResource.id(), Direction.DOWN)
                        && bundle.hasWire(UwuModCommon.FluidResource.id(), Direction.DOWN),
                "Removing Item Wire must preserve Fluid Wire and its entity");
        player.setItemInHand(InteractionHand.MAIN_HAND, fluidStack);
        fluidItem.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, wireHit));
        test.assertTrue(level.getBlockEntity(pos) == bundleEntity && !bundle.hasWire(UwuModCommon.FluidResource.id(), Direction.DOWN)
                        && bundle.hasWire(UwuModCommon.FluidResource.id(), Direction.UP),
                "Removing one face must preserve the other face");
        var topHit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.45, 0), Direction.DOWN, pos, false);
        fluidItem.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, topHit));
        test.assertTrue(level.getBlockState(pos).isAir() && level.getBlockEntity(pos) == null,
                "Removing the last wire must remove the block and entity");
        test.succeed();
    }

    private static int drops(GameTestHelper test, BlockPos pos, BlockItem item) {
        return test.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.5)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    public static void bends(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        var wire = (WireBlock) UwuModCommon.WireBlock.get();
        var floor = wire.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        var wall = wire.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, floor);
        var pad = floor.getShape(level, pos).bounds();
        test.assertTrue(pad.getXsize() == 3.0 / 16 && pad.getYsize() == 1.0 / 16, "Wrong isolated dimensions");
        int[] wireEdges = {0};
        WireShape.at(floor, level, pos, Direction.DOWN).body()
                .forAllEdges((x1, y1, z1, x2, y2, z2) -> wireEdges[0]++);
        test.assertTrue(wireEdges[0] > 0, "Wire body produced no outline edges");

        level.setBlockAndUpdate(pos.east().below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.east(), floor);
        test.assertTrue(floor.getShape(level, pos).bounds().maxX == 1, "Straight run stops short");
        var wireEntity = (iWireBlockEntity) level.getBlockEntity(pos);
        test.assertTrue(wireEntity.findConnectedNetworkPositions().contains(pos.east()),
                "Connected straight wire missing from network positions");

        level.removeBlock(pos.east(), false);
        level.removeBlock(pos.east().below(), false);
        var corner = pos.east().below();
        level.setBlockAndUpdate(corner, wall);
        var top = floor.getShape(level, pos).bounds();
        var side = wall.getShape(level, corner).bounds().move(1, -1, 0);
        test.assertTrue(top.maxX == side.minX && side.maxY == top.maxY, "Gap at exposed edge");
        test.assertTrue(wireEntity.findConnectedNetworkPositions().contains(corner),
                "Connected convex bend missing from network positions");

        level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
        test.assertTrue(floor.getShape(level, pos).bounds().equals(pad), "Wire crossed a solid obstruction");
        test.assertTrue(wireEntity.findConnectedNetworkPositions().size() == 1,
                "Network search crossed a solid obstruction");
        var manager = ServerNetworkManager.create(level);
        var topSource = new BlockSource(level, pos);
        var cornerSource = new BlockSource(level, corner);
        test.assertTrue(!manager.fromSource(topSource).toList().equals(manager.fromSource(cornerSource).toList()),
                "Obstructing a bend left both sides in one network");
        level.removeBlock(pos.east(), false);
        test.assertTrue(manager.fromSource(topSource).toList().equals(manager.fromSource(cornerSource).toList()),
                "Opening the air gap did not reconnect the bend");
        level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
        var inside = floor.setValue(MultifaceBlock.getFaceProperty(Direction.EAST), true);
        level.setBlockAndUpdate(pos, inside);
        test.assertTrue(WireShape.at(inside, level, pos, Direction.DOWN).body().bounds().maxX == 1
                && WireShape.at(inside, level, pos, Direction.EAST).body().bounds().minY == 0,
                "Inside corner did not join");

        var ringOrigin = pos.offset(2, 0, 2);
        var ring = new HashSet<BlockPos>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                if (x != 0 && x != 2 && z != 0 && z != 2) continue;
                var ringPos = ringOrigin.offset(x, 0, z);
                level.setBlockAndUpdate(ringPos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(ringPos, floor);
                ring.add(ringPos);
            }
        }
        var ringEntity = (iWireBlockEntity) level.getBlockEntity(ringOrigin);
        test.assertTrue(ringEntity.findConnectedNetworkPositions().equals(ring),
                "Loop traversal missed wire positions or failed to terminate");

        var terminalPos = pos.offset(-3, 0, 0);
        var inventoryPos = terminalPos.north();
        level.setBlockAndUpdate(terminalPos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(terminalPos, floor);
        level.setBlockAndUpdate(inventoryPos, Blocks.CHEST.defaultBlockState());
        var terminal = (iWireBlockEntity) level.getBlockEntity(terminalPos);
        test.assertTrue(WireConnector.attached(level, terminalPos, level.getBlockState(terminalPos)).size() == 1
                        && terminal.visibleParts().size() == 2,
                "A connected inventory did not produce one visible wire connector");
        test.assertTrue(WireShape.at(floor, level, terminalPos, Direction.DOWN, Set.of(Direction.NORTH))
                        .body().bounds().minZ == 0,
                "The cable did not extend to its inventory connector");
        test.succeed();
    }

    public static void sharedConnector(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var state = UwuModCommon.WireBlock.get().defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true)
                .setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, state);
        var entity = (iWireBlockEntity) level.getBlockEntity(pos);
        entity.addWire(UwuModCommon.FluidResource.id(), Direction.DOWN);
        entity.addWire(UwuModCommon.FluidResource.id(), Direction.WEST);
        level.setBlockAndUpdate(pos.north(), Blocks.CHEST.defaultBlockState());
        var connectors = WireConnector.attached(level, pos, level.getBlockState(pos));
        test.assertTrue(connectors.stream().filter(connector -> connector.direction() == Direction.NORTH).count() == 1,
                "Multiple wire faces and resources must share one connector per direction");
        test.succeed();
    }

    public static void resourceGeometry(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var state = UwuModCommon.WireBlock.get().defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.east().below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, state);
        level.setBlockAndUpdate(pos.east(), state);
        var neighbor = (iWireBlockEntity) level.getBlockEntity(pos.east());
        neighbor.initializeWire(UwuModCommon.FluidResource.id(), Direction.DOWN);
        var item = UwuModCommon.ItemResource.id();
        var disconnected = WireShape.at(state, level, pos, Direction.DOWN, Set.of(), item);
        test.assertTrue(disconnected.body().bounds().maxX < 1,
                "Different resources must not form a visible connection");
        neighbor.addWire(item, Direction.DOWN);
        var connected = WireShape.at(state, level, pos, Direction.DOWN, Set.of(), item);
        test.assertTrue(connected.body().bounds().maxX == 1,
                "Matching resources must connect even when another resource is present");
        test.succeed();
    }

    public static void visiblePartsCache(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var wire = UwuModCommon.WireBlock.get();
        var floor = wire.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        var wall = wire.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, floor);
        var entity = (iWireBlockEntity) level.getBlockEntity(pos);
        var initial = entity.visibleParts();
        test.runAfterDelay(2, () -> {
            test.assertTrue(entity.visibleParts() == initial, "Unchanged visible parts were not cached across ticks");
            level.setBlockAndUpdate(pos.east().below(), wall);
            var bend = entity.visibleParts();
            test.assertTrue(bend != initial && bend.getFirst().body().bounds().maxX > initial.getFirst().body().bounds().maxX,
                    "Diagonal change did not invalidate the visible bend");
            level.setBlockAndUpdate(pos.north(), Blocks.CHEST.defaultBlockState());
            test.assertTrue(entity.visibleParts().size() == 2, "Storage placement did not update connector");
            level.removeBlock(pos.north(), false);
            test.assertTrue(entity.visibleParts().size() == 1, "Storage removal did not update connector");
            test.succeed();
        });
    }

    public static void wrappedCube(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var wire = UwuModCommon.WireBlock.get();
        level.setBlockAndUpdate(center, Blocks.STONE.defaultBlockState());
        for (Direction side : Direction.values()) {
            var face = MultifaceBlock.getFaceProperty(side.getOpposite());
            level.setBlockAndUpdate(center.relative(side), wire.defaultBlockState().setValue(face, true));
        }

        for (Direction side : Direction.values()) {
            var pos = center.relative(side);
            var state = level.getBlockState(pos);
            var shape = WireShape.at(state, level, pos, side.getOpposite());
            for (Direction other : Direction.values()) {
                if (side.getAxis() == other.getAxis()) continue;
                var next = center.relative(other);
                var neighbor = WireShape.at(level.getBlockState(next), level, next, other.getOpposite());
                String edge = side + " to " + other;
                checkSeam(test, shape.body(), neighbor.body(), side, other, "jacket " + edge);
                checkSeam(test, shape.stripe(), neighbor.stripe(), side, other, "stripe " + edge);
            }
        }
        level.removeBlock(center, false);
        for (Direction side : Direction.values()) {
            test.assertTrue(level.getBlockState(center.relative(side)).isAir(), "Floating wire on " + side);
        }
        test.succeed();
    }

    private static void checkSeam(GameTestHelper test, VoxelShape a, VoxelShape b,
                                  Direction from, Direction to, String label) {
        var first = a.move(from.getStepX(), from.getStepY(), from.getStepZ());
        var second = b.move(to.getStepX(), to.getStepY(), to.getStepZ());
        test.assertTrue(!Shapes.joinIsNotEmpty(first, second, BooleanOp.AND), "Overlapping " + label);
        var delta = Vec3.atLowerCornerOf(to.getNormal()).subtract(Vec3.atLowerCornerOf(from.getNormal())).scale(1e-5);
        test.assertTrue(Shapes.joinIsNotEmpty(first.move(delta.x, delta.y, delta.z), second, BooleanOp.AND),
                "Gap in " + label);
    }
}
