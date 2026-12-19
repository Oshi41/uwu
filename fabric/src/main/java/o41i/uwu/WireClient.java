package o41i.uwu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import o41i.uwu.client.WireRenderer;

public final class WireClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererRegistry.register(UwuModCommon.wireType(), WireRenderer::new);
    }
}
