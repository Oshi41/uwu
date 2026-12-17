package o41i.uwu;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.registry.iRegistry;
import o41i.uwu.api.wire.iWireType;
import o41i.uwu.registry.DataStorage;

public class UwuWireTypes extends DataStorage<iWireType<?>> {
    UwuWireTypes() {
        super(iRegistry.create(UwuModCommon.rc("wire_type")));
    }

    public final iRef<iWireType<ItemStack>> ITEM = register(UwuModCommon.rc("item"), null);
    public final iRef<iWireType<Fluid>> FLUID = register(UwuModCommon.rc("fluid"), null);
}
