package o41i.uwu;

import net.minecraft.resources.ResourceLocation;
import o41i.uwu.services.iPlatform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ServiceLoader;

public final class UwuModCommon {
    public static final String MOD_ID = "uwu";
    public static final String EMPTY_STRUCTURE = MOD_ID + ":empty";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    public static final iPlatform Platform = ServiceLoader
            .load(iPlatform.class)
            .findFirst()
            .map(x -> {
                LOG.debug("Loaded {} for service {}", x.getClass(), iPlatform.class);
                return x;
            })
            .orElseThrow(() -> new NullPointerException("Failed to load service for " + iPlatform.class.getName()));

    public static ResourceLocation rc(String id) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, id);
    }

    public static void init() {
        LOG.debug("[{}] mod initializing, mod loader {}", MOD_ID, Platform.platform());
    }
}
