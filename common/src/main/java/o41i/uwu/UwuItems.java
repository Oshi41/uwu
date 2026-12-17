package o41i.uwu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.registry.iRegistry;
import o41i.uwu.registry.DataStorage;

public class UwuItems extends DataStorage<Item> {
    UwuItems() {
        super(iRegistry.createBuiltin(BuiltInRegistries.ITEM));
    }

    public final iRef<Item> ITEM_WIRE = register("item_wire", () -> new Item(new Item.Properties()));
    public final iRef<Item> FLUID_WIRE = register("fluid_wire");
    public final iRef<Item> ENERGY_WIRE = register("energy_wire");
}
