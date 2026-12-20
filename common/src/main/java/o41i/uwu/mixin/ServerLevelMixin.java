package o41i.uwu.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.network.NetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin implements iNetworkManager.iNetworkManagerOwner {
    @Unique private iNetworkManager uwu$_network;

    @Override
    public iNetworkManager uwu$networkManager() {
        if (uwu$_network == null)
            uwu$_network = NetworkManager.create((ServerLevel) (Object) this);
        return uwu$_network;
    }

    @Inject(method = "onBlockStateChange", at = @At("RETURN"))
    private void uwu$blockChanged(BlockPos pos, BlockState before, BlockState after, CallbackInfo ci) {
        var level = (ServerLevel) (Object) this;
        var manager = this.uwu$networkManager();
        if (manager == null)
            return;

        manager.onBlockChanged(level, pos, before, after);
    }
}
