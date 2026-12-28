package o41i.uwu.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.data.iNBT;
import o41i.uwu.api.source.iSource;
import o41i.uwu.wire.WireGeometry.Cell;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

public interface iNetworkManager extends iNBT {
    /** Snapshot of all networks indexed by this source, including indirect chunk membership. */
    Stream<iNetwork> fromSource(iSource<?> source);

    /**
     * Opposite faces of the same wire block can belong to different networks.
     */
    @Nullable iNetwork fromWire(BlockPos pos, Direction face);

    iNetwork create(BlockPos pos);

    ServerLevel level();

    @Nullable BlockState loadedState(BlockPos pos);

    /** Treat unavailable terrain as closed without loading chunks. */
    default Cell wireCell(BlockPos pos) {
        return Cell.of(loadedState(pos));
    }

    void onChunkLoaded(ChunkPos pos);
    void onChunkUnloaded(ChunkPos pos);
    MinecraftServer server();
    boolean isOwnerThread();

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
