package o41i.uwu.api.wire;

import net.minecraft.world.item.ItemStack;
import o41i.uwu.UwuModCommon;

public interface iWireProbe {
    static boolean is(ItemStack stack) {
        if (stack == null) return false;

        return stack.is(UwuModCommon.NetworkSetupItems) || stack.getItem() instanceof iWireProbe;
    }
}
