package o41i.uwu.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import o41i.uwu.api.source.ChunkSource;
import o41i.uwu.network.WireNetworkManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
    @Shadow @Final private ServerLevel level;

    @Inject(method = "onFullChunkStatusChange", at = @At("RETURN"))
    private void uwu$chunkChanged(ChunkPos pos, FullChunkStatus status, CallbackInfo ci) {
        var chunk = new ChunkSource(level, pos);
        var manager = WireNetworkManager.get(level.getServer());
        manager.chunkChanged(chunk, status.isOrAfter(FullChunkStatus.FULL));
    }
}
