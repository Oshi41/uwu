package o41i.uwu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.registry.iRegistry;
import o41i.uwu.registry.DataStorage;

public class UwuCreativeTabs extends DataStorage<CreativeModeTab> {
    UwuCreativeTabs() {
        super(iRegistry.createBuiltin(BuiltInRegistries.CREATIVE_MODE_TAB));
    }

    public final iRef<CreativeModeTab> MAIN = register("main", () -> UwuModCommon.Platform.creativeTabBuilder()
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
