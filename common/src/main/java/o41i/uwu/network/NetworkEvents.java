package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import o41i.uwu.api.network.iNetwork;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Owned by the level, so unloading a dimension releases its networks. */
public final class NetworkEvents {
    public interface Owner {
        NetworkEvents uwu$networkEvents();
    }

    private final Set<ChunkPos> accessible = new HashSet<>();
    private final List<iNetwork<?>> networks = new ArrayList<>();

    public void register(ServerLevel level, iNetwork<?> network) {
        networks.add(network);
        for (ChunkPos pos : accessible) network.onChunkStateChanged(level, pos, true);
    }

    public void chunkChanged(ServerLevel level, ChunkPos pos, boolean loaded) {
        boolean changed = loaded ? accessible.add(pos) : accessible.remove(pos);
        if (!changed) return;
        for (var network : networks) network.onChunkStateChanged(level, pos, loaded);
    }

    public void blockChanged(BlockPos pos) {
        if (networks.isEmpty() || !accessible.contains(new ChunkPos(pos))) return;
        for (var network : networks) network.onNodeChanged(pos);
    }
}
