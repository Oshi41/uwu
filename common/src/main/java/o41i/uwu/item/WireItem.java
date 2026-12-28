package o41i.uwu.item;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.wire.iWireBlockEntity;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

public final class WireItem extends BlockItem {
    private final ResourceLocation resource;
    private final boolean canonical;

    public WireItem(Block block, Properties properties, ResourceLocation resource, boolean canonical) {
        super(block, properties);
        this.resource = resource;
        this.canonical = canonical;
    }

    @Override
    public void registerBlocks(@NotNull Map<Block, Item> blocks, @NotNull Item item) {
        if (canonical) super.registerBlocks(blocks, item);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.literal("Sneak-use on a wire to remove this type from the selected face."));
    }

    @Override
    public @NotNull InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            var track = WireProbeItem.clickedTrack(context);
            if (track == null || !(level.getBlockEntity(track.pos()) instanceof iWireBlockEntity wire)
                    || !wire.hasWire(resource, track.face())) return InteractionResult.PASS;
            if (!level.mayInteract(player, track.pos())
                    || !player.mayUseItemAt(track.pos(), context.getClickedFace(), context.getItemInHand()))
                return InteractionResult.FAIL;
            if (!level.isClientSide) {
                wire.removeWire(resource, track.face());
                if (!player.isCreative()) Block.popResource(level, track.pos(), new ItemStack(this));
                boolean occupied = wire.wireResources().stream().anyMatch(id -> wire.hasWire(id, track.face()));
                if (!occupied) {
                    var state = level.getBlockState(track.pos());
                    var updated = state.setValue(MultifaceBlock.getFaceProperty(track.face()), false);
                    if (MultifaceBlock.availableFaces(updated).isEmpty()) level.removeBlock(track.pos(), false);
                    else level.setBlock(track.pos(), updated, 3);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return super.useOn(context);
    }

    @Override
    public @NotNull InteractionResult place(BlockPlaceContext placement) {
        var level = placement.getLevel();
        var player = placement.getPlayer();
        var pos = placement.getClickedPos();
        var state = level.getBlockState(pos);
        Direction face = placement.getClickedFace().getOpposite();
        if (state.is(getBlock()) && level.getBlockEntity(pos) instanceof iWireBlockEntity wire) {
            if (player != null && (!level.mayInteract(player, pos)
                    || !player.mayUseItemAt(pos, placement.getClickedFace(), placement.getItemInHand())))
                return InteractionResult.FAIL;
            if (wire.hasWire(resource, face)) return InteractionResult.FAIL;
            BlockState updated = ((MultifaceBlock) getBlock()).getStateForPlacement(state, level, pos, face);
            if (!MultifaceBlock.hasFace(state, face) && updated == null) return InteractionResult.FAIL;
            if (!level.isClientSide) {
                wire.addWire(resource, face);
                if (!MultifaceBlock.hasFace(state, face) && !level.setBlock(pos, updated, 3)) {
                    wire.removeWire(resource, face);
                    return InteractionResult.FAIL;
                }
                if (player == null || !player.isCreative()) placement.getItemInHand().shrink(1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.place(placement);
    }

    @Override
    protected boolean placeBlock(@NotNull BlockPlaceContext context, @NotNull BlockState state) {
        if (!super.placeBlock(context, state)) return false;
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof iWireBlockEntity wire) {
            wire.initializeWire(resource, context.getClickedFace().getOpposite());
        }
        return true;
    }
}