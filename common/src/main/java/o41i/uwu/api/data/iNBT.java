package o41i.uwu.api.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;

public interface iNBT {
    void saveAdditional(CompoundTag tag, HolderLookup.Provider registries);

    void loadAdditional(CompoundTag tag, HolderLookup.Provider registries);

    default void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        this.loadAdditional(tag, registries);
    }
}
