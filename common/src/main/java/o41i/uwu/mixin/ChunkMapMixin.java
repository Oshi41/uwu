package o41i.uwu.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.ChunkSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @Inject(method = "onFullChunkStatusChange", at = @At("RETURN"))
    private void uwu$chunkChanged(ChunkPos pos, FullChunkStatus status, CallbackInfo ci) {
        var manager = iNetworkManager.get(level);
        if (manager == null)
            return;

        var source = new ChunkSource(level, pos);
        var loaded = status.isOrAfter(FullChunkStatus.FULL);
        if (loaded) manager.onChunkLoaded(pos);
        manager.fromSource(source).forEach(network -> {
            if (loaded) network.onLoad(source);
            else network.onUnload(source);
        });
    }
}
