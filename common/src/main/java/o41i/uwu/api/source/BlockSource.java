package o41i.uwu.api.source;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uwu.util.UwuUtils;

import java.util.Objects;

public record BlockSource(ExactBlockPos owner) implements iSource<BlockSource.ExactBlockPos> {
    public BlockSource(Level level, BlockPos pos) {
        this(new ExactBlockPos(level, pos.immutable()));
    }

    public BlockSource(BlockEntity be) {
        this(be.getLevel(), be.getBlockPos());
    }

    @Override
    public int hashCode() {
        return this.owner().hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof iSource<?> other
                && Objects.equals(other.owner(), this.owner);
    }

    public record ExactBlockPos(Level level, BlockPos pos) {
        @Override
        public int hashCode() {
            return Objects.hash(UwuUtils.getDim(level), pos);
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof ExactBlockPos(Level level1, BlockPos pos1)
                    && Objects.equals(UwuUtils.getDim(level1), UwuUtils.getDim(this.level))
                    && Objects.equals(pos1, this.pos);
        }
    }
}
