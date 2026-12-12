package o41i.uwu;

import net.minecraft.resources.ResourceLocation;
import o41i.uwu.services.IPlatformHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ServiceLoader;

public class Constants {
    public static final String MOD_ID = "uwu";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    public static final IPlatformHelper Platform = ServiceLoader
            .load(IPlatformHelper.class)
            .findFirst()
            .map(x -> {
                Constants.LOG.debug("Loaded {} for service {}", x.getClass(), IPlatformHelper.class);
                return x;
            })
            .orElseThrow(() -> new NullPointerException("Failed to load service for " + IPlatformHelper.class.getName()));

    public static ResourceLocation rc(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
