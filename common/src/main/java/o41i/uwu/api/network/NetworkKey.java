package o41i.uwu.api.network;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.data.iNBT;

import java.util.Objects;

public class NetworkKey implements iNBT {
    private ChunkPos position = new ChunkPos(0, 0);
    private long ticks;
    private long sequence;

    public NetworkKey() {}

    public NetworkKey(ChunkPos position, long ticks) {
        this(position, ticks, 0);
    }

    public NetworkKey(ChunkPos position, long ticks, long sequence) {
        this.sequence = sequence;
        this.position = Objects.requireNonNull(position);
        this.ticks = ticks;
    }

    public ChunkPos position() {
        return position;
    }

    public long ticks() {
        return ticks;
    }

    public String name() {
        var base = String.format("%s-wire-net-%s-%s-%s", UwuModCommon.MOD_ID, position.x, position.z, ticks);
        return sequence == 0 ? base : base + "-" + sequence;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("sequence", sequence);
        tag.putLong("ticks", ticks);
        tag.putLong("chunk", position.toLong());
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        sequence = tag.getLong("sequence");
        ticks = tag.getLong("ticks");
        position = new ChunkPos(tag.getLong("chunk"));
    }

    @Override
    public int hashCode() {
        return this.name().hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof NetworkKey other && Objects.equals(this.name(), other.name());
    }
}
