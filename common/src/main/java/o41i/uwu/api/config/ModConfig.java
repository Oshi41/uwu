package o41i.uwu.api.config;

import net.minecraft.server.dedicated.Settings;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.data.RefHolder;

import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class ModConfig extends ConfigContainer {
    private final Path path;

    public ModConfig(String name) {
        this.path = UwuModCommon.Platform.configDirectory().resolve(name + ".properties").toAbsolutePath();

        UwuModCommon.Platform.registerConfigReloadListener(this::load);
    }

    public void load() {
        var exists = Files.exists(this.path);

        if (exists)
            load(Settings.loadFromFile(this.path));

        if (!exists || this.isDirty()) {
            this.save();
        }
    }

    public void save() {
        try (Writer writer = Files.newBufferedWriter(this.path)) {
            forEach(x -> x.save(writer));
        } catch (Exception e) {
            UwuModCommon.LOG.error("Failed to save config file", e);
        }
    }

    @Override
    protected ConfigKey createChild(String key) {
        return ConfigKey.root(key);
    }
}
