package o41i.uwu.events;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.data.RefHolder;

import java.util.Optional;
import java.util.function.Supplier;

public class RegisterItemEvent<T> implements Supplier<T> {
    private final Supplier<Registry<T>> registry;
    private final ResourceLocation id;
    private final Supplier<T> createInstance;
    private final RefHolder<T> refHolder = new RefHolder<>();

    public RegisterItemEvent(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<T> createInstance) {
        this.registry = registry;
        this.id = id;
        this.createInstance = createInstance;

        FMLJavaModLoadingContext.get().getModEventBus().register(this);
    }


    public T get() {
        return refHolder.get();
    }

    @SubscribeEvent
    public void registerEvent(RegisterEvent e) {
        var key = registry.get();
        if (key == null) {
            UwuModCommon.LOG.info("Registry is null for {}", id);
            return;
        }

        if (!e.getRegistryKey().equals(key)) {
            UwuModCommon.LOG.debug("Registry key mismatch for {}", id);
            return;
        }

        FMLJavaModLoadingContext.get().getModEventBus().unregister(this);
        e.register(key.key(), id, createInstance);

        var forgeHolder = Optional.ofNullable(e.getForgeRegistry())
                .flatMap(x -> x.getHolder(id));

        if (forgeHolder.isPresent()) {
            refHolder.with(() -> (T) forgeHolder.get().get());
            UwuModCommon.LOG.debug("Forge Registry holder found for {}", id);
            return;
        }


        var vanillaHolder = Optional.ofNullable(e.getVanillaRegistry())
                .flatMap(x -> x.getHolder(id));

        if (vanillaHolder.isPresent()) {
            refHolder.with(() -> (T) vanillaHolder.get().get());
            UwuModCommon.LOG.debug("Vanilla Registry holder found for {}", id);
            return;
        }

        UwuModCommon.LOG.warn("Probably no holder found for {}", id);
    }
}
