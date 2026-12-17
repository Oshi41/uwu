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

    public static UwuItems Items;
    public static UwuBlocks Blocks;
    public static UwuBlockEntities BlockEntities;
    public static UwuCreativeTabs CreativeTabs;
    public static UwuWireTypes WireTypes;
    public static UwuWireFilters WireFilters;
    public static WireSpeedUpgrades WireSpeedUpgrades;

    public static void init() {
        LOG.debug("[{}] mod initializing, mod loader {}", MOD_ID, Platform.loaderName());

        List<DataStorage<?>> registries = List.of(
                Items = new UwuItems(),
                Blocks = new UwuBlocks(),
                BlockEntities = new UwuBlockEntities(),
                CreativeTabs = new UwuCreativeTabs(),
                WireTypes = new UwuWireTypes(),
                WireFilters = new UwuWireFilters(),
                WireSpeedUpgrades = new WireSpeedUpgrades()
        );


        for (DataStorage<?> storage : registries) {
            LOG.debug("[{}] Data Storage of type {} registered {} entities", MOD_ID, storage.registry.id(), storage.REFERENCES.size());
        }
    }
}
