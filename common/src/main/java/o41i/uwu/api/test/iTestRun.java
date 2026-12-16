package o41i.uwu.api.test;

import net.minecraft.gametest.framework.GameTestHelper;
import o41i.uwu.UwuModCommon;

@FunctionalInterface
public interface iTestRun {
    void run(GameTestHelper helper);

    default String name() {
        return this.getClass().getName();
    }

    default String modId() {
        return UwuModCommon.MOD_ID;
    }

    default int timeoutTicks() {
        return 100;
    }

    default String template() {
        return "";
    }
}
