package o41i.uwu.api.network;

import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.data.iNBT;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.*;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

/**
 * Source registrations for one network in a server level. Call on the server thread.
 * Iteration is read-only. Copy the sources before modifying membership during iteration.
 */
public interface iNetwork extends iNBT, Iterable<iSource<?>> {
    NetworkKey id();

    Stream<iUniStorage<?>> storages(iSource<?> source);

    /** A null handle discovers storages or registers the source alone. */
    void onAdd(iSource<?> source, @Nullable iUniStorage<?> storage);

    /** A null handle removes the source and all its storages. */
    void onRemoved(iSource<?> source, @Nullable iUniStorage<?> storage);

    void onBlockChanged(BlockSource source, BlockState oldState, BlockState newState);
    void onNeighbourChanged(BlockSource source, BlockSource neighbour, boolean movedByPiston);

    void onLoad(ChunkSource chunkSource);
    void onUnload(ChunkSource chunkSource);
}
