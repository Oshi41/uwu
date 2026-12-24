package o41i.uwu.api.source;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uwu.api.data.ExactBlockPos;

import java.util.Objects;

public class BlockSource extends iSource<ExactBlockPos> {
    public static final String TYPE = "block";
    static {
        iSource.Loaders.put(TYPE, (compoundTag, provider, minecraftServer) -> {
            var r = new BlockSource();
            r.loadAdditional(compoundTag, provider, minecraftServer);
            return r;
        });
    }

    public BlockSource(Level level, BlockPos pos) {
        this._ref.with(new ExactBlockPos(level, pos));
    }

    public BlockSource(BlockEntity be) {
        this(be.getLevel(), be.getBlockPos());
    }

    public BlockSource() {
        this._ref.with(new ExactBlockPos());
    }

    public ChunkSource asChunkSource() {
        return new ChunkSource(this.get().level(), this.get());
    }

    @Override
    public int hashCode() {
        return this.get().hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof iSource<?> o) {
            return Objects.equals(this.get(), o.get());
        }
        return false;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("type", TYPE);
        this.get().saveAdditional(tag, registries);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        this.get().loadAdditional(tag, registries, server);
    }
}
