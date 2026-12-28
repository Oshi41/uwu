package o41i.uwu.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.data.iNBT;
import o41i.uwu.api.source.iSource;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

public interface iNetworkManager extends iNBT {
    /** Snapshot of all networks indexed by this source, including indirect chunk membership. */
    Stream<iNetwork> fromSource(iSource<?> source);

    iNetwork create(BlockPos pos);

    @Nullable BlockState loadedState(BlockPos pos);
    void onChunkLoaded(ChunkPos pos);
    void onChunkUnloaded(ChunkPos pos);
    MinecraftServer server();

    interface iNetworkManagerOwner {
        iNetworkManager uwu$networkManager();
    }

    @Nullable
    static iNetworkManager get(Level level) {
        if (level instanceof iNetworkManagerOwner owner)
            return owner.uwu$networkManager();

        return null;
    }
}
