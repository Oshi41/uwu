package o41i.uwu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.registry.UwuRegistry;
import o41i.uwu.services.iPlatform;
import o41i.uwu.wire.WireBlock;
import o41i.uwu.wire.WireEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ServiceLoader;

public final class UwuModCommon {
    public static final String MOD_ID = "uwu";
    public static final String EMPTY_STRUCTURE = MOD_ID + ":empty";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    public static final iPlatform Platform = ServiceLoader.load(iPlatform.class)
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Missing platform service"));
    public static ResourceLocation rc(String id) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, id);
    }

    public static final UwuRegistry<Item> Item = new UwuRegistry<>(BuiltInRegistries.ITEM);
    public static final UwuRegistry<Block> Block = new UwuRegistry<>(BuiltInRegistries.BLOCK);
    public static final UwuRegistry<BlockEntityType<?>> BlockEntity = new UwuRegistry<>(BuiltInRegistries.BLOCK_ENTITY_TYPE);
    public static final UwuRegistry<CreativeModeTab> TabsRegistry = new UwuRegistry<>(BuiltInRegistries.CREATIVE_MODE_TAB);

    public static final iRef<Item> ItemWire = Item.ref(rc("item_wire"));
    public static final iRef<Block> WireBlock = Block.ref(ItemWire.id());
    public static final iRef<BlockEntityType<?>> WireBlockEntity = BlockEntity.ref(rc("wire"));
    public static final iRef<CreativeModeTab> CreativeTab = TabsRegistry.ref(rc("uwu"));

    @SuppressWarnings("unchecked")
    public static BlockEntityType<WireEntity> wireType() {
        return (BlockEntityType<WireEntity>) WireBlockEntity.get();
    }

    public static void init() {
        LOG.debug("[{}] mod initializing, mod loader {}", MOD_ID, Platform.platform());
        WireBlock.register(WireBlock::new);
        ItemWire.register(() -> new BlockItem(WireBlock.get(), new Item.Properties()));
        CreativeTab.register(() -> Platform.creativeTabBuilder()
                .title(Component.translatable("itemGroup.uwu.main"))
                .icon(() -> ItemWire.get().getDefaultInstance())
                .displayItems((parameters, output) -> output.accept(ItemWire.get()))
                .build());
    }
}
