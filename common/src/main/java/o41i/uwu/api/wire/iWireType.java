package o41i.uwu.api.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uwu.api.cap.iUniStorage;
import org.jetbrains.annotations.Nullable;

public interface iWireType<T> {
    int color();

    @Nullable
    default iUniStorage<T> create(Entity entity) {
        if (entity != null) {
            return this.create(entity.level(), entity.blockPosition());
        }

        return null;
    }

    @Nullable
   default iUniStorage<T> create(BlockEntity entity) {
        if (entity != null && entity.getLevel() != null) {
            return this.create(entity.getLevel(), entity.getBlockPos());
        }

        return null;
    }

    @Nullable
    iUniStorage<T> create(Level level, BlockPos pos);
}
