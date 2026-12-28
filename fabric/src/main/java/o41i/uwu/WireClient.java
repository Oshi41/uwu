package o41i.uwu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import o41i.uwu.client.WireNetworkHighlight;
import o41i.uwu.client.WireRenderer;
import o41i.uwu.item.WireProbeItem;
import o41i.uwu.wire.WireEntity;

public final class WireClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererProvider<WireEntity> renderer = WireRenderer::new;
        BlockEntityRendererRegistry.register(UwuModCommon.WireBlockEntity.get(), renderer);
        ClientTickEvents.END_CLIENT_TICK.register(client -> WireNetworkHighlight.update());
        WireProbeItem.onClientSelection(WireNetworkHighlight::select);
    }
}
