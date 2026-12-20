package o41i.uwu.api.source;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import o41i.uwu.api.data.ExactChunkPos;

import java.util.Objects;

public class ChunkSource extends iSource<ExactChunkPos> {
    public static final String TYPE = "chunk";
    static {
        iSource.Loaders.put(TYPE, (compoundTag, provider, minecraftServer) -> {
            var r = new ChunkSource();
            r._ref.with(ExactChunkPos.load(compoundTag, provider, minecraftServer));
            return r;
        });
    }

    public ChunkSource(Level level, ChunkPos pos) {
        this._ref.with(new ExactChunkPos(level, pos));
    }

    public ChunkSource(Level level, BlockPos pos) {
        this._ref.with(new ExactChunkPos(level, pos));
    }

    public ChunkSource() {
        this._ref.with(new ExactChunkPos());
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.get());
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof iSource<?> other
                && Objects.equals(this.get(), other.get());
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("type", TYPE);
        this.get().saveAdditional(tag, registries);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        this._ref.with(ExactChunkPos.load(tag, registries, server));
    }
}
