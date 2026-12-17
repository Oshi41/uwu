package o41i.uwu.services;

import net.minecraft.core.Registry;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

public interface IPlatformHelper {
    CreativeModeTab.Builder creativeTabBuilder();

    /** The returned supplier may return null until the new registry event. */
    <T> Supplier<Registry<T>> createRegistry(ResourceKey<Registry<T>> key);

    /**
     * Declare an entry during mod initialization. Fabric uses the supplied registry immediately.
     * Forge and NeoForge invoke the factory during the matching registry's RegisterEvent.
     */
    <T> void register(ResourceKey<Registry<T>> key, ResourceLocation name,
                      Supplier<Registry<T>> registry, Supplier<T> factory);

    /**
     * Gets the name of the current platform
     *
     * @return The name of the current platform.
     */
    String loaderName();

    /**
     * Checks if a mod with the given id is loaded.
     *
     * @param modId The mod to check if it is loaded.
     * @return True if the mod is loaded, false otherwise.
     */
    boolean isModLoaded(String modId);

    /**
     * Check if the game is currently in a development environment.
     *
     * @return True if in a development environment, false otherwise.
     */
    boolean isDev();

    /**
     * Check if game tests are enabled.
     *
     * @return True if game tests are enabled, false otherwise.
     */
    boolean isGameTestEnabled();
}
