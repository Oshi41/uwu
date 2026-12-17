package o41i.uwu.mixin;

import net.minecraft.gametest.framework.TestFunction;
import o41i.uwu.UwuModCommon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TestFunction.class)
public abstract class TestFunctionMixin {
    @Inject(method = "structureName", at = @At("RETURN"), cancellable = true)
    public void structureNameMixin(CallbackInfoReturnable<String> cir) {
        var value = cir.getReturnValue();
        if (value != null && !value.equals(UwuModCommon.EMPTY_STRUCTURE) && value.contains(UwuModCommon.EMPTY_STRUCTURE)) {
            cir.setReturnValue(UwuModCommon.EMPTY_STRUCTURE);
        }
    }
}
