package o41i.uwu.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.api.transfer.iTransferRule;

import java.util.stream.Stream;

/** One server level and resource type. All calls run on the server thread. */
public interface iNetwork<T> {
    Stream<iUniStorage<T>> allNodes();

    /** Reachable inventories, excluding the sender. */
    Stream<iUniStorage<T>> connections(iUniStorage<T> from);

    iTransferResult<T> process(iTransferRule<T> request);

    /** Notify after placement, state changes or inventory capability changes. */
    void onNodeChanged(BlockPos pos);

    void onChunkStateChanged(Level level, ChunkPos pos, boolean isLoaded);

    void associate(iUniStorage<T> node);

    void onNodeRemoved(Level level, BlockPos pos);
}
