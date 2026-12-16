package o41i.uwu;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.event.RegisterGameTestsEvent;
import o41i.uwu.platform.ForgePlatformHelper;

@Mod(UwuModCommon.MOD_ID)
public class UwuMod {

    public UwuMod() {
        var eventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ((ForgePlatformHelper) UwuModCommon.Platform).bind(eventBus);
        UwuModCommon.init();
    }
}
