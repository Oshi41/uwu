package o41i.uwu;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.registry.iRegistry;
import o41i.uwu.api.wire.iWireType;
import o41i.uwu.api.wire.upgrades.iSpeedUpgrade;
import o41i.uwu.api.wire.upgrades.iWireFilter;
import o41i.uwu.services.IPlatformHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.function.Supplier;
import java.util.stream.Stream;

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

    public static void init() {
        LOG.debug("[{}] mod initializing, mod loader {}", MOD_ID, Platform.loaderName());

        UwuModCommon.Registries.all().forEach(reg -> {
            LOG.debug("[{}] {} registry created", MOD_ID, reg.id());
        });

        UwuModCommon.DataRef.all().forEach(ref -> {
            LOG.debug("[{}] {} data reference installed", MOD_ID, ref.fullId());
        });
    }

    public static class Registries {
        private Registries() {

        }

        private static List<iRegistry<?>> _allRegistries = new ArrayList<>();

        private static <T> iRegistry<T> create(Registry<T> existing) {
            var result = iRegistry.createBuiltin(existing);
            _allRegistries.add(result);
            return result;
        }

        private static <T> iRegistry<T> create(String id) {
            var result = iRegistry.<T>create(rc(id));
            _allRegistries.add(result);
            return result;
        }

        private static Stream<iRegistry<?>> all() {
            return _allRegistries.stream();
        }


        public static final iRegistry<Item> ITEM = create(BuiltInRegistries.ITEM);
        public static final iRegistry<Block> BLOCK = create(BuiltInRegistries.BLOCK);
        public static final iRegistry<BlockEntityType<?>> BLOCK_ENTITY_TYPE = create(BuiltInRegistries.BLOCK_ENTITY_TYPE);
        public static final iRegistry<CreativeModeTab> CREATIVE_MODE_TAB = create(BuiltInRegistries.CREATIVE_MODE_TAB);

        public static final iRegistry<iWireType<?>> WIRE_TYPE = create("wire_type");
        public static final iRegistry<iSpeedUpgrade> WIRE_SPEED_UPGRADE = create("wire_speed_upgrade");
        public static final iRegistry<iWireFilter<?>> WIRE_FILTER = create("wire_filter");
    }

    public static class DataRef {
        private DataRef() {
        }

        private static final List<iRef<?>> _allRegistries = new ArrayList<>();

        private static <T> iRef<T> create(iRegistry<T> reg, String id) {
            iRef<T> ref = reg.get(rc(id));
            _allRegistries.add(ref);
            return ref;
        }

        private static <T> iRef<T> create(iRegistry<T> reg, String id, Supplier<T> createInstance) {
            iRef<T> ref = reg.register(rc(id), createInstance);
            _allRegistries.add(ref);
            return ref;
        }


        private static Stream<iRef<?>> all() {
            return _allRegistries.stream();
        }


        public static final iRef<Item> ITEM_WIRE = create(Registries.ITEM, "item_wire", () -> new Item(new Item.Properties()));
        public static final iRef<Item> FLUID_WIRE = create(Registries.ITEM, "fluid_wire");
        public static final iRef<Item> ENERGY_WIRE = create(Registries.ITEM, "energy_wire");
        public static final iRef<Block> WIRE_BLOCK = create(Registries.BLOCK, "wire");
        public static final iRef<BlockEntityType<?>> WIRE_BLOCK_ENTITY = create(Registries.BLOCK_ENTITY_TYPE, "wire");
        public static final iRef<CreativeModeTab> MAIN_TAB = create(Registries.CREATIVE_MODE_TAB, "main", () -> Platform.creativeTabBuilder()
                .title(Component.translatable("itemGroup.uwu.main"))
                .icon(() -> DataRef.ITEM_WIRE.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    BuiltInRegistries.ITEM.entrySet()
                            .stream()
                            .filter(x -> x.getKey().location().getNamespace().equals(MOD_ID))
                            .forEach(x -> output.accept(x.getValue()));
                })
                .build());
    }
}
