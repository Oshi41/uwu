package o41i.uwu.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;
import o41i.uwu.services.IPlatformHelper;
import o41i.uwu.tests.GameTests;

import java.util.function.Supplier;

public class NeoForgePlatformHelper implements IPlatformHelper {
    private IEventBus bus;

    public void bind(IEventBus bus) {
        this.bus = bus;
        this.bus.addListener((RegisterGameTestsEvent e) -> e.register(GameTests.class));
    }


    @Override
    public <T> Supplier<Registry<T>> createRegistry(ResourceKey<Registry<T>> key) {
        Registry<T> registry = new RegistryBuilder<>(key).create();
        bus.addListener((NewRegistryEvent event) -> event.register(registry));
        return () -> registry;
    }

    @Override
    public <T> void register(ResourceKey<Registry<T>> key, ResourceLocation name,
                             Supplier<Registry<T>> registry, Supplier<T> factory) {
        bus.addListener((RegisterEvent event) -> event.register(key, name, factory));
    }

    @Override
    public String loaderName() {
        return "NeoForge";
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
        return Boolean.getBoolean("neoforge.gameTestServer") && Boolean.getBoolean("neoforge.enableGameTest");
    }
}
