package o41i.uwu.api.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import o41i.uwu.api.data.iNBT;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.wire.iWireBlockEntity;
import o41i.uwu.network.WireRoutes.Track;
import o41i.uwu.wire.WireGeometry.Cell;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.stream.Stream;

/**
 * Side-local network access. The server manager owns transfer networks; the client manager
 * keeps only loaded wire topology needed for rendering.
 */
public interface iNetworkManager extends iNBT {
    /** Snapshot of all networks indexed by this source, including indirect chunk membership. */
    Stream<iNetwork> fromSource(iSource<?> source);

    /**
     * Opposite faces of the same wire block can belong to different networks.
     */
    @Nullable iNetwork fromWire(BlockPos pos, Direction face);

    /**
     * Creates a transfer network on the server; client managers return {@code null}.
     */
    @Nullable iNetwork create(BlockPos pos);

    /**
     * Merge server network owners; only used while reconciling server topology.
     */
    iNetwork merge(Set<iNetwork> connected);

    /**
     * Mark persistent manager state as changed.
     */
    void markDirty();

    Level level();

    @Nullable BlockState loadedState(BlockPos pos);

    /** Treat unavailable terrain as closed without loading chunks. */
    default Cell wireCell(BlockPos pos) {
        return Cell.of(loadedState(pos));
    }

    /**
     * Loaded faces carrying one resource; unavailable wire entities are closed.
     */
    default Cell wireCell(BlockPos pos, ResourceLocation resource) {
        var cell = wireCell(pos);
        if (cell.faces().isEmpty()) return cell;
        var level = level();
        if (level == null || !(level.getBlockEntity(pos) instanceof iWireBlockEntity wire)) return Cell.CLOSED;
        var faces = new java.util.HashSet<>(wire.wireFaces(resource));
        faces.retainAll(cell.faces());
        return new Cell(false, Set.copyOf(faces));
    }

    default Set<ResourceLocation> wireResources(BlockPos pos) {
        if (wireCell(pos).faces().isEmpty() || level() == null) return Set.of();
        return level().getBlockEntity(pos) instanceof iWireBlockEntity wire ? wire.wireResources() : Set.of();
    }

    default @Nullable iNetwork fromWire(BlockPos pos, Direction face, ResourceLocation resource) {
        return fromSource(new o41i.uwu.api.source.BlockSource(level(), pos))
                .filter(network -> network.faces(new o41i.uwu.api.source.BlockSource(level(), pos), resource).contains(face))
                .findFirst().orElse(null);
    }

    /**
     * Updates this side's network state after a block-state transition.
     */
    void onBlockChanged(BlockPos pos, BlockState before, BlockState after);

    /**
     * Invalidate topology after wire resource occupancy changes without a block-state change.
     * Call on this manager's owning thread after updating the block entity. Unloaded positions
     * are ignored and are reconciled by the normal chunk-load callback.
     */
    default void onWireTopologyChanged(BlockPos pos) {
        var state = loadedState(pos);
        if (state != null) onBlockChanged(pos, state, state);
    }

    void onChunkLoaded(ChunkPos pos);

    void onChunkUnloaded(ChunkPos pos);

    /**
     * Cached loaded tracks in the selected component within the supplied render radius.
     */
    default Set<Track> nodesNear(Track selected, Vec3 center, long range) {
        return Set.of();
    }

    @Nullable MinecraftServer server();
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
