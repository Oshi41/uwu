package o41i.uwu.network;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.*;
import org.jetbrains.annotations.NotNull;

import java.util.stream.Stream;

/**
 * Owns persisted networks and indexes each network's source registrations.
 */
public final class NetworkManager extends SavedData implements iNetworkManager {
    final Level level;
    private final Multimap<iSource<?>, iNetwork> networkMap = HashMultimap.create();

    public static NetworkManager create(ServerLevel level) {
        var factory = new Factory<>(() -> new NetworkManager(level),
                (tag, registries) -> new NetworkManager(level, tag, registries),
                DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        return level.getDataStorage().computeIfAbsent(factory, UwuModCommon.MOD_ID + "-networks");
    }

    NetworkManager(Level level) {
        this.level = level;
    }

    private NetworkManager(Level level, CompoundTag tag, HolderLookup.Provider registries) {
        this(level);
        loadAdditional(tag, registries);
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag pTag, HolderLookup.@NotNull Provider pRegistries) {
        this.saveAdditional(pTag, pRegistries);
        return pTag;
    }

    @Override
    public Stream<iNetwork> fromSource(iSource<?> source) {
        return this.networkMap.get(source).stream();
    }

    @Override
    public iNetwork create(BlockPos pos) {
        return new Network(this, new NetworkKey(new ChunkPos(pos), this.level.getDayTime())) {
            @Override
            protected void afterAdded(iSource<?> source, iUniStorage<?> storage) {
                networkMap.put(source, this);
            }

            @Override
            protected void afterRemoved(iSource<?> source, iUniStorage<?> storage) {
                networkMap.remove(source, this);
            }
        };
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        var networks = this.networkMap.values().stream().distinct().toList();
        var list = new ListTag();

        for (var net : networks) {
            var t = new CompoundTag();
            net.saveAdditional(t, registries);
            list.add(t);
        }

        if (!list.isEmpty())
            tag.put("networks", list);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        this.networkMap.clear();

        if (tag.get("networks") instanceof ListTag list) {
            for (Tag rawTag : list) {
                if (rawTag instanceof CompoundTag t) {
                    var created = this.create(BlockPos.ZERO);
                    created.loadAdditional(t, registries, server);
                }
            }
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        throw new UnsupportedOperationException();
    }
}
