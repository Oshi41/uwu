package o41i.uwu.api.source;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.data.RefHolder;
import o41i.uwu.api.data.iNBT;
import org.apache.commons.lang3.function.TriFunction;

import org.jetbrains.annotations.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public abstract class iSource<T> implements iNBT, Supplier<T> {
    public static final Map<String, TriFunction<CompoundTag, HolderLookup.Provider, MinecraftServer, iSource<?>>> Loaders = new HashMap<>();

    // SavedData can be read before the first instance of any built-in source exists.
    static {
        register(BlockSource.TYPE, BlockSource::new);
        register(ChunkSource.TYPE, ChunkSource::new);
        register(EntitySource.TYPE, EntitySource::new);
        register(ItemStackSource.TYPE, ItemStackSource::new);
    }

    private static void register(String type, Supplier<iSource<?>> factory) {
        Loaders.put(type, (tag, registries, server) -> {
            var source = factory.get();
            source.loadAdditional(tag, registries, server);
            return source;
        });
    }

    protected final RefHolder<T> _ref = new RefHolder<>();

    @Override
    @Nullable
    public T get() {
        return _ref.get();
    }

    public abstract int hashCode();
    public abstract boolean equals(Object obj);

    @Override
    public abstract void saveAdditional(CompoundTag tag, HolderLookup.Provider registries);

    @Override
    public abstract void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server);

    @Override
    public final void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        throw new UnsupportedOperationException("Use loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server)");
    }

    public static iSource<?> load(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        var type = tag.getString("type");
        var func = Loaders.get(type);
        if (func == null) {
            UwuModCommon.LOG.warn("Unknown source type: {}", type);
            return null;
        }

        return func.apply(tag, registries, server);
    }
}
