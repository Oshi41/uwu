package o41i.uwu;

import net.minecraft.gametest.framework.GameTestRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import o41i.uwu.platform.NeoForgePlatformHelper;

@Mod(UwuModCommon.MOD_ID)
@GameTestHolder
public class UwuMod {
    public UwuMod(IEventBus eventBus) {
        ((NeoForgePlatformHelper) UwuModCommon.Platform).bind(eventBus);
        UwuModCommon.init();
    }
}
