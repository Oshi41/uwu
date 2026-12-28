package o41i.uwu.mixin;

import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.wire.WireVisualCache;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientChunkCache.class)
abstract class ClientChunkCacheMixin {
    @Shadow
    @Final
    private ClientLevel level;

    @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
    private void uwu$chunkLoaded(CallbackInfoReturnable<LevelChunk> ci) {
        var chunk = ci.getReturnValue();
        if (chunk == null) return;

        WireVisualCache.chunkChanged(level, chunk.getPos());

        var manager = iNetworkManager.get(level);
        if (manager != null) manager.onChunkLoaded(chunk.getPos());
    }

    @Inject(method = "drop", at = @At("RETURN"))
    private void uwu$chunkUnloaded(ChunkPos pos, CallbackInfo ci) {
        WireVisualCache.chunkChanged(level, pos);
        var manager = iNetworkManager.get(level);
        if (manager != null) manager.onChunkUnloaded(pos);
    }
}
