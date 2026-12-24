package o41i.uwu.wire;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;
import org.jetbrains.annotations.Nullable;

public final class WireBlock extends MultifaceBlock implements EntityBlock {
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
    protected MapCodec<WireBlock> codec() {
        return CODEC;
    }

    @Override
    public MultifaceSpreader getSpreader() {
        return spreader;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        // Full removal goes through the loot table. A partial support loss keeps the block entity.
        if (!level.isClientSide && replacement.is(this)) {
            int removed = availableFaces(state).size() - availableFaces(replacement).size();
            if (removed > 0) popResource(level, pos, new ItemStack(this, removed));
        }
    }

    @Override
    public WireEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WireEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    // Lighting runs on worker threads. It must never resolve the neighbor-dependent selection shape.
    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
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
    protected void neighborChanged(BlockState pState, Level pLevel, BlockPos pPos, Block pNeighborBlock, BlockPos pNeighborPos, boolean pMovedByPiston) {
        super.neighborChanged(pState, pLevel, pPos, pNeighborBlock, pNeighborPos, pMovedByPiston);
        var manager = iNetworkManager.get(pLevel);
        if (manager == null) return;

        var source = new BlockSource(pLevel, pPos);
        var neighbour = new BlockSource(pLevel, pNeighborPos);
        manager.fromSource(source).forEach(network ->
                network.onNeighbourChanged(source, neighbour, pMovedByPiston));
    }
}
