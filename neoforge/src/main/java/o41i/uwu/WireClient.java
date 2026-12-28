package o41i.uwu;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import o41i.uwu.client.WireNetworkHighlight;
import o41i.uwu.client.WireRenderer;
import o41i.uwu.item.WireProbeItem;

@EventBusSubscriber(modid = UwuModCommon.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class WireClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(UwuModCommon.WireBlockEntity.get(), WireRenderer::new);
        WireProbeItem.onClientSelection(WireNetworkHighlight::select);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tick) -> WireNetworkHighlight.update());
    }
}
