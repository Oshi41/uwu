package o41i.uwu;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import o41i.uwu.tests.NetworkChecks;
import o41i.uwu.tests.WireChecks;

@GameTestHolder(UwuModCommon.MOD_ID)
@PrefixGameTestTemplate(false)
public class WireGameTests {
    @GameTest(template = "wire_test")
    public void networkSources(GameTestHelper helper) {
        NetworkChecks.sources(helper);
    }

    @GameTest(template = "wire_test")
    public void networkLifecycle(GameTestHelper helper) {
        NetworkChecks.lifecycle(helper);
    }

    @GameTest(template = "wire_test")
    public void networkMerge(GameTestHelper helper) {
        NetworkChecks.merge(helper);
    }

    @GameTest(template = "wire_test")
    public void networkChunks(GameTestHelper helper) {
        NetworkChecks.chunks(helper);
    }

    @GameTest(template = "wire_test")
    public void creativeTab(GameTestHelper helper) {
        WireChecks.creativeTab(helper);
    }

    @GameTest(template = "wire_test")
    public void placement(GameTestHelper helper) {
        WireChecks.placement(helper);
    }

    @GameTest(template = "wire_test")
    public void bends(GameTestHelper helper) {
        WireChecks.bends(helper);
    }

    @GameTest(template = "wire_test")
    public void wrappedCube(GameTestHelper helper) {
        WireChecks.wrappedCube(helper);
    }
}
