package o41i.uwu.api.source;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import o41i.uwu.util.UwuUtils;

import java.util.Objects;

public record ChunkSource(ExactChunkPos owner) implements iSource<ChunkSource.ExactChunkPos> {
    public ChunkSource(Level level, ChunkPos pos) {
        this(new ExactChunkPos(level, pos));
    }

    public ChunkSource(Level level, BlockPos pos) {
        this(level, new ChunkPos(pos));
    }

    @Override
    public int hashCode() {
        return this.owner().hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof iSource<?> other
                && Objects.equals(this.owner(), other.owner());
    }

    public record ExactChunkPos(Level level, ChunkPos pos) {
        @Override
        public int hashCode() {
            return Objects.hash(UwuUtils.getDim(this.level), this.pos);
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof ExactChunkPos(Level level1, ChunkPos pos1)
                    && Objects.equals(UwuUtils.getDim(this.level), UwuUtils.getDim(level1))
                    && Objects.equals(this.pos, pos1);
        }
    }
}
