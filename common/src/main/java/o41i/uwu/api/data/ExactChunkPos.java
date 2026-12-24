package o41i.uwu.api.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.Objects;
import java.util.function.Supplier;

public class ExactChunkPos extends ChunkPos implements iExactPos {
    private final RefHolder<Level> _level = new RefHolder<>();
    private ResourceLocation _dim;

    public ExactChunkPos(Level level, ChunkPos pos) {
        super(pos.toLong());
        _dim = level == null ? ResourceLocation.withDefaultNamespace("overworld") : level.dimension().location();
        _level.with(level);
    }

    public ExactChunkPos(Level level, BlockPos pos) {
        this(level, new ChunkPos(pos));
    }

    public ExactChunkPos(ExactBlockPos pos) {
        this(pos.level(), new ChunkPos(pos));
    }

    ExactChunkPos(ResourceLocation dim, ChunkPos pos, Supplier<Level> getLevel) {
        super(pos.toLong());
        _dim = dim;
        _level.with(getLevel);
    }

    public ExactChunkPos(){
        super(0);
    }

    public static ExactChunkPos load(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        var dim = ResourceLocation.parse(tag.getString("dim"));
        var pos = new ChunkPos(tag.getLong("chunk"));
        var key = ResourceKey.create(Registries.DIMENSION, dim);
        return new ExactChunkPos(key.location(), pos, () -> server == null ? null : server.getLevel(key));
    }

    @Override
    public Level level() {
        return _level.get();
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("dim", _dim.toString());
        tag.putLong("chunk", this.toLong());
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        throw new UnsupportedOperationException("Cannot load additional data for ExactChunkPos");
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), _dim);
    }

    @Override
    public boolean equals(Object pOther) {
        return pOther instanceof ExactChunkPos pos
                && Objects.equals(_dim, pos._dim)
                && super.equals(pOther);
    }
}
