package o41i.uwu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.wire.iWireType;
import o41i.uwu.registry.CommonRegistry;

public class UwuRegistries {
    public static class UwuItems extends CommonRegistry<Item> {
        UwuItems() {
            super(BuiltInRegistries.ITEM);
        }

        public final iRef<Item> ITEM_WIRE = register("item_wire", () -> new Item(new Item.Properties()));
        public final iRef<Item> FLUID_WIRE = get("fluid_wire");
        public final iRef<Item> ENERGY_WIRE = get("energy_wire");
    }

    public static class UwuBlocks extends CommonRegistry<Block> {
        UwuBlocks() {
            super(BuiltInRegistries.BLOCK);
        }

        public final iRef<Block> WIRE = get("wire");
    }

    public static class UwuBlockEntities extends CommonRegistry<BlockEntityType<?>> {
        UwuBlockEntities() {
            super(BuiltInRegistries.BLOCK_ENTITY_TYPE);
        }

        public final iRef<BlockEntityType<?>> WIRE = get("wire");
    }

    public static class UwuCreativeTabs extends CommonRegistry<CreativeModeTab> {
        UwuCreativeTabs() {
            super(BuiltInRegistries.CREATIVE_MODE_TAB);
        }

        public final iRef<CreativeModeTab> MAIN = get("main").register(() -> UwuModCommon.Platform.creativeTabBuilder()
                .title(Component.translatable("itemGroup.uwu.main"))
                .icon(() -> UwuModCommon.Items.ITEM_WIRE.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    BuiltInRegistries.ITEM.entrySet()
                            .stream()
                            .filter(x -> x.getKey().location().getNamespace().equals(UwuModCommon.MOD_ID))
                            .forEach(x -> output.accept(x.getValue()));
                })
                .build());
    }

    public static class UwuWireTypes extends CommonRegistry<iWireType<?>> {
        private static final ResourceLocation _id = UwuModCommon.rc("wire_type");

        UwuWireTypes() {
            super(_id, UwuModCommon.Platform.createRegistry(ResourceKey.createRegistryKey(_id)));
        }

        public final iRef<iWireType<ItemStack>> ITEMS = (iRef<iWireType<ItemStack>>) (Object) get("items");
        public final iRef<iWireType<Fluid>> FLUIDS = (iRef<iWireType<Fluid>>) (Object) get("fluids");
    }
}
