package o41i.uwu.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.wire.iWireBlock;
import o41i.uwu.network.WireRoutes;
import o41i.uwu.network.WireRoutes.Track;
import o41i.uwu.util.UwuUtils;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Stream;

/**
 * Caches loaded client wire components for rendering; it never creates transfer networks.
 */
public final class ClientNetworkManager implements iNetworkManager {
    private final ClientLevel level;
    private final Thread ownerThread;
    private final Set<Long> loadedChunks = new HashSet<>();
    private final Map<Track, Component> componentsByTrack = new HashMap<>();
    private final Map<BlockPos, Set<Component>> componentsByPosition = new HashMap<>();
    private final Map<Long, Set<Component>> componentsByChunk = new HashMap<>();

    public ClientNetworkManager(ClientLevel level) {
        this.level = level;
        ownerThread = Thread.currentThread();
    }

    private static <K> void removeIndex(Map<K, Set<Component>> index, K key, Component component) {
        var values = index.get(key);
        if (values == null) return;
        values.remove(component);
        if (values.isEmpty()) index.remove(key);
    }

    private static Set<BlockPos> nearbyPositions(Set<Track> tracks) {
        var positions = new HashSet<BlockPos>();
        for (var track : tracks) positions.addAll(nearbyPositions(track.pos()));
        return positions;
    }

    private static Set<BlockPos> nearbyPositions(BlockPos center) {
        var positions = new HashSet<BlockPos>();
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) + Math.abs(y) + Math.abs(z) <= 2)
                        positions.add(center.offset(x, y, z));
                }
            }
        }
        return positions;
    }

    @Override
    public Stream<iNetwork> fromSource(iSource<?> source) {
        return Stream.empty();
    }

    @Override
    @Nullable
    public iNetwork fromWire(BlockPos pos, Direction face) {
        return null;
    }

    @Override
    @Nullable
    public iNetwork create(BlockPos pos) {
        return null;
    }

    @Override
    public iNetwork merge(Set<iNetwork> connected) {
        throw new UnsupportedOperationException("Client managers do not own transfer networks");
    }

    @Override
    public void markDirty() {
    }

    @Override
    public ClientLevel level() {
        return level;
    }

    @Override
    @Nullable
    public BlockState loadedState(BlockPos pos) {
        return UwuUtils.isChunkLoaded(level, pos) ? level.getBlockState(pos) : null;
    }

    @Override
    public void onBlockChanged(BlockPos pos, BlockState before, BlockState after) {
        var nearby = nearbyPositions(pos);
        var affected = componentsAt(nearby);
        var seeds = wireTracksAt(Set.of(pos));
        notifyHighlight(rebuild(affected, seeds));
    }

    @Override
    public void onChunkLoaded(ChunkPos pos) {
        loadedChunks.add(pos.toLong());
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) {
            loadedChunks.remove(pos.toLong());
            return;
        }

        var seeds = new LinkedHashSet<Track>();
        for (var block : chunk.getBlockEntitiesPos()) {
            var state = chunk.getBlockState(block);
            if (!iWireBlock.is(state)) continue;
            for (var face : MultifaceBlock.availableFaces(state))
                seeds.add(new Track(block.immutable(), face));
        }
        var affected = componentsInNeighbouringChunks(pos);
        affected.addAll(componentsAt(nearbyPositions(seeds)));
        notifyHighlight(rebuild(affected, seeds));
    }

    @Override
    public void onChunkUnloaded(ChunkPos pos) {
        var origin = new BlockPos(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ());
        if (UwuUtils.isChunkLoaded(level, origin) || !loadedChunks.remove(pos.toLong())) return;

        var affected = componentsInNeighbouringChunks(pos);
        var seeds = new LinkedHashSet<Track>();
        affected.forEach(component -> seeds.addAll(component.tracks));
        notifyHighlight(rebuild(affected, seeds));
    }

    @Override
    @Nullable
    public MinecraftServer server() {
        return null;
    }

    @Override
    public boolean isOwnerThread() {
        return Thread.currentThread() == ownerThread;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
    }

    /**
     * Returns the cached tracks in the selected component that are within render range.
     */
    public Set<Track> nodesNear(Track selected, Vec3 center, long range) {
        long chunkKey = ChunkPos.asLong(selected.pos());
        if (UwuUtils.isChunkLoaded(level, selected.pos()) && !loadedChunks.contains(chunkKey))
            onChunkLoaded(new ChunkPos(selected.pos()));
        var component = componentsByTrack.get(selected);
        if (component == null) return Set.of();

        double rangeSquared = (double) range * range;
        int minChunkX = SectionPos.blockToSectionCoord((int) Math.floor(center.x() - range));
        int maxChunkX = SectionPos.blockToSectionCoord((int) Math.floor(center.x() + range));
        int minChunkZ = SectionPos.blockToSectionCoord((int) Math.floor(center.z() - range));
        int maxChunkZ = SectionPos.blockToSectionCoord((int) Math.floor(center.z() + range));
        var result = new HashSet<Track>();
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                for (var track : component.tracksByChunk.getOrDefault(ChunkPos.asLong(x, z), Set.of())) {
                    if (track.pos().getCenter().distanceToSqr(center) <= rangeSquared) result.add(track);
                }
            }
        }
        return Set.copyOf(result);
    }

    private Set<Track> rebuild(Set<Component> affected, Set<Track> seeds) {
        var changed = new HashSet<Track>();
        for (var component : affected) {
            changed.addAll(component.tracks);
            remove(component);
            seeds.addAll(component.tracks);
        }

        var visited = new HashSet<Track>();
        for (var start : seeds) {
            if (visited.contains(start) || !isTrackLoaded(start)) continue;
            var tracks = new HashSet<Track>();
            WireRoutes.visitConnected(level, UwuModCommon.WireBlock.get(), start, tracks::add);
            if (tracks.isEmpty()) continue;
            visited.addAll(tracks);
            changed.addAll(tracks);
            add(new Component(Set.copyOf(tracks)));
        }
        return Set.copyOf(changed);
    }

    private boolean isTrackLoaded(Track track) {
        var state = loadedState(track.pos());
        return iWireBlock.is(state) && MultifaceBlock.availableFaces(state).contains(track.face());
    }

    private void add(Component component) {
        for (var track : component.tracks) {
            componentsByTrack.put(track, component);
            componentsByPosition.computeIfAbsent(track.pos(), ignored -> new HashSet<>()).add(component);
            componentsByChunk.computeIfAbsent(ChunkPos.asLong(track.pos()), ignored -> new HashSet<>()).add(component);
        }
    }

    private void remove(Component component) {
        for (var track : component.tracks) {
            componentsByTrack.remove(track, component);
            removeIndex(componentsByPosition, track.pos(), component);
            removeIndex(componentsByChunk, ChunkPos.asLong(track.pos()), component);
        }
    }

    private Set<Component> componentsAt(Set<BlockPos> positions) {
        var result = new HashSet<Component>();
        for (var pos : positions) result.addAll(componentsByPosition.getOrDefault(pos, Set.of()));
        return result;
    }

    private Set<Component> componentsInNeighbouringChunks(ChunkPos pos) {
        var result = new HashSet<Component>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                result.addAll(componentsByChunk.getOrDefault(
                        ChunkPos.asLong(pos.x + x, pos.z + z), Set.of()));
            }
        }
        return result;
    }

    private Set<Track> wireTracksAt(Set<BlockPos> positions) {
        var result = new LinkedHashSet<Track>();
        for (var pos : positions) {
            var state = loadedState(pos);
            if (!iWireBlock.is(state)) continue;
            for (var face : MultifaceBlock.availableFaces(state)) result.add(new Track(pos.immutable(), face));
        }
        return result;
    }

    private void notifyHighlight(Set<Track> changed) {
        if (!changed.isEmpty()) WireNetworkHighlight.networkChanged(this, changed);
    }

    private record Component(Set<Track> tracks, Map<Long, Set<Track>> tracksByChunk) {
        Component(Set<Track> tracks) {
            this(tracks, byChunk(tracks));
        }

        private static Map<Long, Set<Track>> byChunk(Set<Track> tracks) {
            var result = new HashMap<Long, Set<Track>>();
            for (var track : tracks)
                result.computeIfAbsent(ChunkPos.asLong(track.pos()), ignored -> new HashSet<>()).add(track);
            result.replaceAll((ignored, values) -> Set.copyOf(values));
            return Map.copyOf(result);
        }
    }
}
