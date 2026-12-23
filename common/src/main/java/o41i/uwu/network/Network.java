package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.source.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Network-local registrations that reactively maintain the manager's shared indexes. */
public final class Network implements iNetwork {
    private final NetworkManager manager;
    private NetworkKey id;
    private final Set<iSource<?>> sources = new HashSet<>();
    private final Set<iSource<?>> explicit = new HashSet<>();
    private final Set<iSource<?>> dirty = new HashSet<>();
    private final Multimap<iSource<?>, iUniStorage<?>> storagesBySource = HashMultimap.create();

    Network(NetworkManager manager, NetworkKey id) {
        this.manager = manager;
        this.id = id;
    }

    private void requireServerThread() {
        NetworkThread.requireServerThread(manager.level);
    }

    @Override
    public NetworkKey id() {
        return new NetworkKey(id.position(), id.ticks());
    }

    @Override
    public Set<iSource<?>> dirty() {
        return Set.copyOf(dirty);
    }

    @Override
    public Stream<iSource<?>> getAllNodes() {
        return Set.copyOf(sources).stream();
    }

    @Override
    public Stream<iUniStorage<?>> getStorages(iSource<?> source) {
        return Set.copyOf(storagesBySource.get(source)).stream();
    }

    @Override
    public Stream<iUniStorage<?>> getConnections(iUniStorage<?> from) {
        if (!storagesBySource.values().contains(from)) return Stream.empty();
        return Set.copyOf(storagesBySource.values()).stream()
                .filter(storage -> storage != from);
    }

    @Override
    public void add(iSource<?> source, iUniStorage<?> storage) {
        requireServerThread();
        if (source == null) throw new IllegalArgumentException("Source cannot be null");
        if (source instanceof ChunkSource && storage != null) {
            throw new IllegalArgumentException("Chunks cannot register storage handles");
        }
        if (!(source instanceof ChunkSource || source instanceof BlockSource
                || source instanceof EntitySource<?> || source instanceof ItemStackSource)) {
            throw new IllegalArgumentException("Unsupported source: " + source.getClass().getName());
        }
        if (!belongsToLevel(source)) {
            throw new IllegalArgumentException("Source belongs to a different level");
        }

        if (sources.add(source)) {
            manager.sourceAdded(this, source);
            markDirty(source);
        }
        if (storage == null) {
            var discovered = manager.level == null ? List.<iUniStorage<?>>of()
                    : UwuModCommon.wireStorages(source).toList();
            if (discovered.isEmpty()) {
                if (explicit.add(source)) markDirty(source);
            } else {
                for (var candidate : discovered) {
                    if (storagesBySource.put(source, candidate)) markDirty(source);
                }
            }
        } else if (storagesBySource.put(source, storage)) {
            markDirty(source);
        }
    }

    @Override
    public void remove(iSource<?> source, iUniStorage<?> storage) {
        requireServerThread();
        if (source == null || !sources.contains(source)) return;

        boolean changed;
        if (storage == null) {
            explicit.remove(source);
            storagesBySource.removeAll(source);
            changed = true;
        } else {
            changed = storagesBySource.remove(source, storage);
        }
        if (!changed) return;

        markDirty(source);
        if (!explicit.contains(source) && !storagesBySource.containsKey(source)) {
            sources.remove(source);
            manager.sourceRemoved(this, source);
        }
    }

    @Override
    public void update(iSource<?> source) {
        requireServerThread();
        if (source == null || !sources.contains(source)) return;
        if (source instanceof EntitySource<?> entity) manager.entityMoved(this, entity);
        markDirty(source);
    }

    private void markDirty(iSource<?> source) {
        dirty.add(source);
        manager.setDirty();
    }

    private boolean belongsToLevel(iSource<?> source) {
        return switch (source) {
            case ChunkSource chunk -> chunk.get().level() == manager.level;
            case BlockSource block -> block.get().level() == manager.level;
            case EntitySource<?> entity -> entity.get() != null && entity.get().level() == manager.level;
            case ItemStackSource ignored -> true;
            default -> false;
        };
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        requireServerThread();
        id.saveAdditional(tag, registries);
        var savedSources = new ListTag();
        for (var source : sources) {
            var data = new CompoundTag();
            if (source instanceof ChunkSource chunk) {
                data.putString("type", "chunk");
                data.putLong("pos", chunk.get().toLong());
            } else if (source instanceof BlockSource block) {
                data.putString("type", "block");
                data.putLong("pos", block.get().asLong());
            } else {
                continue;
            }
            data.putBoolean("explicit", explicit.contains(source));
            savedSources.add(data);
        }
        tag.remove("nodes");
        if (!savedSources.isEmpty()) tag.put("nodes", savedSources);
        dirty.clear();
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        requireServerThread();
        manager.unregisterNetwork(this);
        manager.removeSources(this, Set.copyOf(sources));
        sources.clear();
        explicit.clear();
        storagesBySource.clear();
        dirty.clear();
        id = new NetworkKey();
        id.loadAdditional(tag, registries);

        if (tag.contains("nodes", Tag.TAG_LIST)) {
            for (var raw : tag.getList("nodes", Tag.TAG_COMPOUND)) {
                var data = (CompoundTag) raw;
                iSource<?> source = switch (data.getString("type")) {
                    case "chunk" -> new ChunkSource(manager.level, new ChunkPos(data.getLong("pos")));
                    case "block" -> new BlockSource(manager.level, net.minecraft.core.BlockPos.of(data.getLong("pos")));
                    default -> null;
                };
                if (source == null) continue;

                sources.add(source);
                if (data.getBoolean("explicit")) {
                    explicit.add(source);
                } else if (source instanceof BlockSource) {
                    if (manager.level != null) {
                        for (var storage : UwuModCommon.wireStorages(source).toList()) {
                            storagesBySource.put(source, storage);
                        }
                    }
                }
                manager.sourceAdded(this, source);
            }
        }
        manager.registerNetwork(this);
    }
}
