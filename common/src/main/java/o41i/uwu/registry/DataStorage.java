package o41i.uwu.registry;

import net.minecraft.resources.ResourceLocation;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.registry.iRegistry;

import java.util.*;
import java.util.function.Supplier;

public abstract class DataStorage<T> {
    public final Map<ResourceLocation, iRef<? extends T>> REFERENCES = new HashMap<>();

    public final iRegistry<T> registry;

    public DataStorage(iRegistry<T> registry) {
        this.registry = registry;
    }

    protected ResourceLocation create(String id) {
        return UwuModCommon.rc(id);
    }

    protected iRef<T> register(String id) {
        return this.register(this.create(id), null);
    }

    protected iRef<T> register(String id, Supplier<T> supplier) {
        return this.register(this.create(id), supplier);
    }

    protected <TChild extends  T> iRef<TChild> register(ResourceLocation id, Supplier<T> supplier) {
        var result = (iRef<TChild>) (supplier == null
                ? registry.get(id)
                : registry.register(id, supplier));
        this.REFERENCES.put(id, result);
        return result;
    }
}
