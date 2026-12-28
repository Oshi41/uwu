package o41i.uwu;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import o41i.uwu.client.WireNetworkHighlight;
import o41i.uwu.client.WireRenderer;
import o41i.uwu.item.WireProbeItem;

@EventBusSubscriber(modid = UwuModCommon.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class WireClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(UwuModCommon.WireBlockEntity.get(), WireRenderer::new);
        WireProbeItem.onClientSelection(WireNetworkHighlight::select);
        MinecraftForge.EVENT_BUS.addListener((ClientTickEvent.Post tick) -> WireNetworkHighlight.update());
    }
}
