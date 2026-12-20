package o41i.uwu.api.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

public interface iExactPos extends iNBT {
    Level level();

    boolean equals(Object o);
    int hashCode();

    @Override
    default void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        throw new UnsupportedOperationException();
    }

    @Override
    void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server);
}
