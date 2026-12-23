package o41i.uwu.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.data.iNBT;
import o41i.uwu.api.source.iSource;

import java.util.stream.Stream;

public interface iNetworkManager extends iNBT {
    void onBlockCreated(Level level, BlockPos pos, BlockState state);
    void onBlockChanged(Level level, BlockPos pos, BlockState oldState, BlockState newState);
    void onBlockRemoved(Level level, BlockPos pos, BlockState state);

    void onChunkLoaded(Level level, ChunkPos pos);
    void onChunkUnloaded(Level level, ChunkPos pos);

    void onNeighbourUpdated(Level level, BlockPos pos, BlockState pState, Block neighbourBlock, BlockPos neighbourPos, boolean movedByPiston);

    default void onEntityMoved(Level level, iSource<?> source) {
    }

    iNetwork fromName(NetworkKey key);
    Stream<iNetwork> fromSource(iSource<?> source);


    interface iNetworkManagerOwner {
        iNetworkManager uwu$networkManager();
    }
    static iNetworkManager get(Level level) {
        if (level instanceof iNetworkManagerOwner owner)
            return owner.uwu$networkManager();

        return null;
    }
}
