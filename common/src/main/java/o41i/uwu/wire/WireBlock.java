package o41i.uwu.wire;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.wire.iWireBlock;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class WireBlock extends MultifaceBlock implements iWireBlock {
    private static final MapCodec<WireBlock> CODEC = simpleCodec(WireBlock::new);
    private final MultifaceSpreader spreader = new MultifaceSpreader(this);

    public WireBlock() {
        this(Properties.of().noCollission().noOcclusion().dynamicShape().instabreak()
                .pushReaction(PushReaction.DESTROY));
    }

    private WireBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull MapCodec<WireBlock> codec() {
        return CODEC;
    }

    @Override
    public @NotNull MultifaceSpreader getSpreader() {
        return spreader;
    }

    @Override
    protected boolean canBeReplaced(@NotNull BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().is(asItem()) && !hasFace(state, context.getClickedFace().getOpposite());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        // Only use the selected support. Vanilla multiface placement also tries unrelated faces.
        BlockPos pos = context.getClickedPos();
        var level = context.getLevel();
        return getStateForPlacement(level.getBlockState(pos), level, pos, context.getClickedFace().getOpposite());
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        // Full removal goes through the loot table. A partial support loss keeps the block entity.
        if (!level.isClientSide && replacement.is(this)) {
            int removed = availableFaces(state).size() - availableFaces(replacement).size();
            if (removed > 0) popResource(level, pos, new ItemStack(this, removed));
        }
    }

    @Override
    protected @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.INVISIBLE;
    }

    // Lighting runs on worker threads. It must never resolve the neighbor-dependent selection shape.
    @Override
    protected boolean propagatesSkylightDown(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return true;
    }

    @Override
    protected @NotNull VoxelShape getOcclusionShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        VoxelShape result = Shapes.empty();
        for (Direction face : DIRECTIONS) {
            if (hasFace(state, face)) {
                VoxelShape part = WireShape.at(state, level, pos, face).body();
                result = result.isEmpty() ? part : Shapes.or(result, part);
            }
        }
        return result;
    }

    @Override
    protected void neighborChanged(@NotNull BlockState pState, @NotNull Level pLevel, @NotNull BlockPos pPos, @NotNull Block pNeighborBlock, @NotNull BlockPos pNeighborPos, boolean pMovedByPiston) {
        super.neighborChanged(pState, pLevel, pPos, pNeighborBlock, pNeighborPos, pMovedByPiston);
        var manager = iNetworkManager.get(pLevel);
        if (manager == null) return;

        var source = new BlockSource(pLevel, pPos);
        var neighbour = new BlockSource(pLevel, pNeighborPos);
        manager.fromSource(source).forEach(network ->
                network.onNeighbourChanged(source, neighbour, pMovedByPiston));
    }
}
