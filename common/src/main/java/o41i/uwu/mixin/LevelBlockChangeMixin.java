package o41i.uwu.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.wire.WireVisualCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
abstract class LevelBlockChangeMixin {
    @Inject(method = "onBlockStateChange", at = @At("RETURN"))
    private void uwu$blockChanged(BlockPos pos, BlockState before, BlockState after, CallbackInfo ci) {
        WireVisualCache.blockChanged((Level) (Object) this, pos);
        var manager = iNetworkManager.get((Level) (Object) this);
        if (manager != null) manager.onBlockChanged(pos, before, after);
    }
}
