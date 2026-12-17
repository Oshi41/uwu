package o41i.uwu;

import net.minecraft.resources.ResourceLocation;
import o41i.uwu.registry.DataStorage;
import o41i.uwu.services.IPlatformHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

public final class UwuModCommon {
    public static final String MOD_ID = "uwu";
    public static final String EMPTY_STRUCTURE = MOD_ID + ":empty";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    public static final IPlatformHelper Platform = ServiceLoader
            .load(IPlatformHelper.class)
            .findFirst()
            .map(x -> {
                LOG.debug("Loaded {} for service {}", x.getClass(), IPlatformHelper.class);
                return x;
            })
            .orElseThrow(() -> new NullPointerException("Failed to load service for " + IPlatformHelper.class.getName()));

    public static ResourceLocation rc(String id) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, id);
    }

    public static UwuRegistries.UwuItems Items;
    public static UwuRegistries.UwuBlocks Blocks;
    public static UwuRegistries.UwuBlockEntities BlockEntities;
    public static UwuRegistries.UwuCreativeTabs CreativeTabs;
    public static UwuRegistries.UwuWireTypes WireTypes;

    public static void init() {
        LOG.debug("[{}] mod initializing, mod loader {}", MOD_ID, Platform.loaderName());

        var registries = List.of(
                Items = new UwuRegistries.UwuItems(),
                Blocks = new UwuRegistries.UwuBlocks(),
                BlockEntities = new UwuRegistries.UwuBlockEntities(),
                CreativeTabs = new UwuRegistries.UwuCreativeTabs(),
                WireTypes = new UwuRegistries.UwuWireTypes()
        );


        for (var storage : registries) {
            LOG.debug("[{}] Data Storage of type {} registered {} entities", MOD_ID, storage.id(), storage.size());
        }
    }
}
