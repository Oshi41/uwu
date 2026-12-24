package o41i.uwu.api.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import java.util.Objects;

public class ExactBlockPos extends BlockPos implements iExactPos {
    private final RefHolder<Level> _level = new RefHolder<>();
    private ResourceLocation _dim;

    public ExactBlockPos(Level level, BlockPos pos) {
        super(pos);
        _dim = level == null ? ResourceLocation.withDefaultNamespace("overworld") : level.dimension().location();
        _level.with(level);
    }

    public ExactBlockPos() {
        super(BlockPos.ZERO);
    }

    @Override
    public Level level() {
        return _level.get();
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), _dim);
    }

    @Override
    public boolean equals(Object pOther) {
        return pOther instanceof ExactBlockPos pos
                && Objects.equals(pos._dim, _dim)
                && super.equals(pOther);
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("dim", _dim.toString());
        tag.putLong("blockPos", this.asLong());
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        _dim = ResourceLocation.parse(tag.getString("dim"));
        var pos = BlockPos.of(tag.getLong("blockPos"));
        this.setX(pos.getX());
        this.setY(pos.getY());
        this.setZ(pos.getZ());

        _level.clear();
        _level.with(() -> {
            var key = ResourceKey.create(Registries.DIMENSION, _dim);
            return server == null ? null : server.getLevel(key);
        });
    }
}
