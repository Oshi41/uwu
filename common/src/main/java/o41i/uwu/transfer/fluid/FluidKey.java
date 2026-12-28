package o41i.uwu.transfer.fluid;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluid;

public record FluidKey(Fluid fluid, DataComponentPatch components, CompoundTag forgeTag) {
    public FluidKey(Fluid fluid, DataComponentPatch components) {
        this(fluid, components, null);
    }

    public FluidKey {
        forgeTag = forgeTag == null ? null : forgeTag.copy();
    }

    @Override
    public CompoundTag forgeTag() {
        return forgeTag == null ? null : forgeTag.copy();
    }
}