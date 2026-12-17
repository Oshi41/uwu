package o41i.uwu.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import org.jetbrains.annotations.Nullable;

/** Loader-specific access. Only inspect the supplied loaded chunk. */
public interface ConduitAdapter<T> {
    /** Positions of compatible wires on chunk load, e.g. from a wire block entity index. */
    Iterable<BlockPos> wires(LevelChunk chunk);

    /** Units per game tick. Return zero for anything other than a compatible wire. */
    long capacity(LevelChunk chunk, BlockPos pos);

    /** Return a stable handle for each available external inventory. */
    @Nullable iUniStorage<T> storage(LevelChunk chunk, BlockPos pos);

    /**
     * Atomically move at most limit units of the requested stack directly between
     * the two inventories. Return the actual moved stack, or null if nothing moved.
     * Implement using platform transactions or rollback on partial acceptance.
     */
    @Nullable iUniStack<T> move(iUniStorage<T> from, iUniStorage<T> to, iUniStack<T> stack, long limit);
}
