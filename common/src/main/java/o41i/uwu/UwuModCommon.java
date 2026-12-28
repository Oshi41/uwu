package o41i.uwu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.config.UwuConfig;
import o41i.uwu.item.WireItem;
import o41i.uwu.item.WireProbeItem;
import o41i.uwu.registry.UwuRegistry;
import o41i.uwu.services.iPlatform;
import o41i.uwu.transfer.fluid.FluidKey;
import o41i.uwu.transfer.item.ItemStackStorage;
import o41i.uwu.wire.WireBlock;
import o41i.uwu.wire.WireEntity;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Stream;

public final class UwuModCommon {
    public static final iPlatform Platform = ServiceLoader.load(iPlatform.class)
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Missing platform service"));

    public static final String MOD_ID = "uwu";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    public static final String EMPTY_STRUCTURE = MOD_ID + ":empty";
    public static ResourceLocation rc(String id) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, id);
    }

    public static final UwuRegistry<Item> Item = new UwuRegistry<>(BuiltInRegistries.ITEM);
    public static final UwuRegistry<Block> Block = new UwuRegistry<>(BuiltInRegistries.BLOCK);
    public static final UwuRegistry<BlockEntityType<?>> BlockEntity = new UwuRegistry<>(BuiltInRegistries.BLOCK_ENTITY_TYPE);
    public static final UwuRegistry<CreativeModeTab> TabsRegistry = new UwuRegistry<>(BuiltInRegistries.CREATIVE_MODE_TAB);
    public static final UwuRegistry<iWireResource<?>> WireResourcesRegistry = new UwuRegistry<>(rc("wire_resource"));

    public static final iRef<Item> ItemWire = Item.ref(rc("item_wire"));
    public static final iRef<Item> FluidWire = Item.ref(rc("fluid_wire"));
    public static final iRef<Item> WireProbe = Item.ref(rc("wire_probe"));
    public static final iRef<Block> WireBlock = Block.ref(rc("wire"));
    public static final iRef<BlockEntityType<? extends WireEntity>> WireBlockEntity = BlockEntity.ref(WireBlock.id());
    public static final iRef<CreativeModeTab> CreativeTab = TabsRegistry.ref(rc("uwu"));
    public static final iRef<iWireResource<ItemStack>> ItemResource = WireResourcesRegistry.ref(rc("item"));
    public static final iRef<iWireResource<FluidKey>> FluidResource = WireResourcesRegistry.ref(rc("fluid"));

    public static final TagKey<Item> NetworkSetupItems = TagKey.create(Registries.ITEM, rc("network_setup_items"));
    public static final TagKey<Block> WireBlocks = TagKey.create(Registries.BLOCK, rc("wires"));

    public static final UwuConfig CONFIG = new UwuConfig();

    public static Stream<iUniStorage<?>> wireStorages(iSource<?> source) {
        var storages = Stream.<iUniStorage<?>>builder();
        for (var id : Set.copyOf(WireResourcesRegistry.ids())) {
            var resource = WireResourcesRegistry.get(id);
            if (resource == null) continue;
            var storage = resource.create(source);
            if (storage != null) storages.add(storage);
        }
        return storages.build();
    }

    public static void init() {
        LOG.debug("[{}] mod initializing, mod loader {}", MOD_ID, Platform.platform());
        CONFIG.load();
        ItemResource.register(() -> new iWireResource<>() {
            @Override
            public ResourceLocation id() {
                return ItemResource.id();
            }

            @Override
            public int color() {
                return 0xE60B4F3A;
            }

            @Override
            public @Nullable iUniStorage<ItemStack> create(iSource<?> source) {
                var storage = UwuModCommon.Platform.itemStorage(source);
                return storage != null ? storage : ItemStackStorage.from(source);
            }
        });
        FluidResource.register(() -> new iWireResource<>() {
            @Override
            public ResourceLocation id() {
                return FluidResource.id();
            }

            @Override
            public int color() {
                return 0xE63F76E4;
            }

            @Override
            public @Nullable iUniStorage<FluidKey> create(iSource<?> source) {
                return UwuModCommon.Platform.fluidStorage(source);
            }
        });
        WireBlock.register(WireBlock::new);
        ItemWire.register(() -> new WireItem(WireBlock.get(), new Item.Properties(), rc("item"), true));
        FluidWire.register(() -> new WireItem(WireBlock.get(), new Item.Properties(), rc("fluid"), false));
        WireProbe.register(() -> new WireProbeItem(new Item.Properties().stacksTo(1)));
        CreativeTab.register(() -> Platform.creativeTabBuilder()
                .title(Component.translatable("itemGroup.uwu.main"))
                .icon(() -> ItemWire.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    output.accept(ItemWire.get());
                    output.accept(FluidWire.get());
                    output.accept(WireProbe.get());
                })
                .build());
    }
}
