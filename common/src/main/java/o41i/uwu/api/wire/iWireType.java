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
    iUniStorage<T> create(Entity entity);

    @Nullable
    iUniStorage<T> create(BlockEntity entity);

    @Nullable
    iUniStorage<T> create(Level level, BlockPos pos);
}
