package o41i.uwu;


import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(Constants.MOD_ID)
public class UwuMod {

    public UwuMod(IEventBus eventBus) {
        eventBus.addListener(this::onRegister);
    }

    @SubscribeEvent
    private void onRegister(RegisterEvent event) {
        event.register();
    }
}
