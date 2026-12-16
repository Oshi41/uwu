package o41i.uwu.api.cap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.jetbrains.annotations.Nullable;

public interface iSource<T> {
    T underlying();
    BlockPos pos();
    Level level();

    @Nullable
    Integer slot();
    @Nullable
    Direction side();

    static <T extends Entity> iSource<T> of(T entity) {
        record Source<E extends Entity>(E underlying) implements iSource<E> {
            public BlockPos pos() { return underlying.blockPosition(); }
            public Level level() { return underlying.level(); }
            public Integer slot() { return null; }
            public Direction side() { return null; }
        }
        return new Source<>(entity);
    }

    static <T extends BlockEntity> iSource<T> of(T entity) {
        return block(entity, null, null);
    }

    static <T extends BlockEntity> iSource<T> ofSlot(T entity, int slot) {
        return block(entity, slot, null);
    }

    static <T extends BlockEntity> iSource<T> ofSide(T entity, Direction side) {
        return block(entity, null, side);
    }

    private static <T extends BlockEntity> iSource<T> block(T entity, Integer slot, Direction side) {
        record Source<B extends BlockEntity>(B underlying, Integer slot, Direction side) implements iSource<B> {
            public BlockPos pos() { return underlying.getBlockPos(); }
            public Level level() { return underlying.getLevel(); }
        }
        return new Source<>(entity, slot, side);
    }
}
