package o41i.uwu.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.UwuModCommon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class WireEntity extends BlockEntity {
    private long lastSample = Long.MIN_VALUE;
    private BlockState lastState;
    private List<Direction> faces;
    private List<WireShape> parts;
    private List<WireShape> view;

    public WireEntity(BlockPos pos, BlockState state) {
        super(UwuModCommon.WireBlockEntity.get(), pos, state);
    }

    /**
     * Sample visible wires at most once per tick, including diagonal neighbors across convex bends.
     */
    public List<WireShape> visibleParts() {
        if (level == null) return List.of();
        BlockState state = getBlockState();
        long now = level.getGameTime();
        if (lastState != state) {
            faces = List.copyOf(MultifaceBlock.availableFaces(state));
            parts = new ArrayList<>(faces.size());
            view = Collections.unmodifiableList(parts);
            lastState = state;
        } else if (lastSample == now) {
            return view;
        }
        parts.clear();
        for (Direction face : faces) {
            parts.add(WireShape.at(state, level, worldPosition, face));
        }
        lastSample = now;
        return view;
    }
}
