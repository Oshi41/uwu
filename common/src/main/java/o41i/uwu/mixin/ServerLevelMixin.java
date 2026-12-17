package o41i.uwu.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.network.NetworkEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin implements NetworkEvents.Owner {
    @Unique private final NetworkEvents uwu$events = new NetworkEvents();

    @Override
    public NetworkEvents uwu$networkEvents() {
        return uwu$events;
    }

    @Inject(method = "onBlockStateChange", at = @At("RETURN"))
    private void uwu$blockChanged(BlockPos pos, BlockState before, BlockState after, CallbackInfo ci) {
        uwu$events.blockChanged(pos);
    }
}
