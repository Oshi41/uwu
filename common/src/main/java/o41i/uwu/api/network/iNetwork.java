package o41i.uwu.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.api.transfer.iTransferRule;

import java.util.stream.Stream;

public interface iNetwork {
    // all available nodes in current network
    Stream<iUniStorage<?>> allNodes();

    // all nodes connected to given node
    <T> Stream<iUniStorage<T>> connections(iUniStorage<T> from);

    // attempting to process transfer request
    iTransferResult<?> process(iTransferRule<?> request);

    //#region Events

    // handle (un)loaded chunks
    void onChunkStateChanged(Level level, ChunkPos pos, boolean isLoaded);

    // attach new node to the network
    void associate(iUniStorage<?> node);

    // occurred when node was removed from the network
    void onNodeRemoved(Level level, BlockPos pos);

    //#endregion
}
