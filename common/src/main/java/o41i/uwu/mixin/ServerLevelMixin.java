package o41i.uwu.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.network.WireNetworkManager;
import o41i.uwu.wire.WireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method = "onBlockStateChange", at = @At("RETURN"))
    private void uwu$blockChanged(BlockPos pos, BlockState before, BlockState after, CallbackInfo ci) {
        if (before.isAir() == after.isAir() && !(before.getBlock() instanceof WireBlock)
                && !(after.getBlock() instanceof WireBlock)) return;
        var level = (ServerLevel) (Object) this;
        var manager = WireNetworkManager.get(level.getServer());
        var block = new BlockSource(level, pos);
        for (var network : manager.from(new ChunkSource(level, pos))) network.update(block);
    }
}
