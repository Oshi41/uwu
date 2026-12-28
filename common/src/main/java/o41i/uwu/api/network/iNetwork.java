package o41i.uwu.api.network;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.data.iNBT;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.api.source.iSource;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Source registrations for one network in a server level. Call on the server thread.
 * Iteration is read-only. Copy the sources before modifying membership during iteration.
 */
public interface iNetwork extends iNBT, Iterable<iSource<?>> {
    NetworkKey id();


    /** Number of registered sources, including dormant nodes. */
    int size();

    /**
     * Number of sources with currently active storage handles.
     */
    default int activeSize() {
        return (int) StreamSupport.stream(this.spliterator(), false)
                .filter(x -> this.storages(x).findAny().isPresent())
                .count();
    }

    /** Current routes in deterministic selection order, recalculated on demand. */
    iRoutes routes();

    /** Force a new snapshot from registered handles and currently loaded wire faces. */
    iRoutes recalculateRoutes();

    /** Notify the network of an external connectivity change without calculating routes. */
    void invalidateRoutes();

    Stream<iUniStorage<?>> storages(iSource<?> source);

    /** A null handle discovers storages or registers the source alone. */
    void onAdd(iSource<?> source, @Nullable iUniStorage<?> storage);

    /** A null handle removes the source and all its storages. */
    void onRemoved(iSource<?> source, @Nullable iUniStorage<?> storage);

    void onBlockChanged(BlockSource source, BlockState oldState, BlockState newState);
    void onNeighbourChanged(BlockSource source, BlockSource neighbour, boolean movedByPiston);

    void onLoad(ChunkSource chunkSource);
    void onUnload(ChunkSource chunkSource);

    /**
     * Wire faces currently owned by this network at a block source.
     */
    Set<Direction> faces(BlockSource source);

    Set<Direction> faces(BlockSource source, ResourceLocation resource);

    /**
     * Whether a wire source contacts an adjacent endpoint.
     */
    boolean contacts(BlockSource wire, BlockSource endpoint);

    /**
     * Whether any source currently contributes wire topology.
     */
    boolean hasWires();

    /**
     * Sources indexed under the given chunk.
     */
    Set<iSource<?>> inChunk(ChunkSource chunkSource);

    /**
     * Reconcile the loaded wire and storage sources after a topology rebuild.
     */
    void reconcile(Map<BlockSource, Set<Direction>> wires, Set<BlockSource> endpoints);

    void reconcileResources(Map<ResourceLocation, Map<BlockSource, Set<Direction>>> wires, Set<BlockSource> endpoints);

    /**
     * Merge another network's source registrations into this network.
     */
    void absorb(iNetwork other);
}
