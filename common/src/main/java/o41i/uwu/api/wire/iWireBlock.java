package o41i.uwu.api.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.UwuModCommon;
import o41i.uwu.wire.WireEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface iWireBlock extends EntityBlock {
    static boolean is(BlockState state) {
        if (state == null) return false;

        return state.is(UwuModCommon.WireBlocks) || state.getBlock() instanceof iWireBlock;
    }

    static boolean is(BlockEntity e) {
        return e instanceof iWireBlockEntity;
    }

    static boolean is(ItemStack stack) {
        if (stack == null) return false;

        return stack.getItem() instanceof BlockItem bi
                && iWireBlock.is(bi.getBlock().defaultBlockState());
    }

    @Override
    @Nullable
    default BlockEntity newBlockEntity(@NotNull BlockPos pPos, @NotNull BlockState pState) {
        return new WireEntity(pPos, pState);
    }
}
