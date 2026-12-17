package o41i.uwu.platform;

import net.minecraft.core.Registry;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.registries.NewRegistryEvent;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.RegistryBuilder;
import o41i.uwu.UwuModCommon;
import o41i.uwu.services.IPlatformHelper;
import o41i.uwu.tests.FluidGameTests;
import o41i.uwu.tests.GameTests;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class ForgePlatformHelper implements IPlatformHelper {
    @Override
    public CreativeModeTab.Builder creativeTabBuilder() {
        return CreativeModeTab.builder();
    }

    private final Map<ResourceKey<?>, List<Consumer<RegisterEvent>>> registrations = new HashMap<>();
    private IEventBus bus;

    public void bind(IEventBus bus) {
        this.bus = bus;
        this.bus.addListener((RegisterGameTestsEvent e) -> {
            e.register(GameTests.class);
            e.register(FluidGameTests.class);
        });
        this.bus.addListener((RegisterEvent e) -> {
            var handlers = registrations.remove(e.getRegistryKey());
            if (handlers != null) {
                UwuModCommon.LOG.info("[{}] Registering {} item(s)", e.getRegistryKey(), handlers.size());
                handlers.forEach(r -> r.accept(e));
            }
        });
    }


    @Override
    public <T> Supplier<Registry<T>> createRegistry(ResourceKey<Registry<T>> key) {
        bus.addListener((NewRegistryEvent event) ->
                event.create(new RegistryBuilder<T>().setName(key.location()).hasTags()));
        // Forge installs the vanilla wrapper in the root registry during NewRegistryEvent.
        return () -> lookup(key);
    }

    @SuppressWarnings("unchecked")
    private static <T> Registry<T> lookup(ResourceKey<Registry<T>> key) {
        return (Registry<T>) BuiltInRegistries.REGISTRY.get(key.location());
    }

    @Override
    public <T> void register(ResourceKey<Registry<T>> key, ResourceLocation name,
                             Supplier<Registry<T>> registry, Supplier<T> factory) {
        registrations.computeIfAbsent(key, ignored -> new ArrayList<>())
                .add(event -> event.register(key, name, factory));
    }

    @Override
    public String loaderName() {
        return "Forge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean isDev() {
        return !FMLLoader.isProduction();
    }

    /**
     * Check if game tests are enabled.
     *
     * @return True if game tests are enabled, false otherwise.
     */
    @Override
    public boolean isGameTestEnabled() {
        return Boolean.getBoolean("forge.gameTestServer") && Boolean.getBoolean("forge.enableGameTest");
    }
}
