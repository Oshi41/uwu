package o41i.uwu;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import o41i.uwu.tests.NetworkChecks;
import o41i.uwu.tests.WireChecks;

public class WireGameTests {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void networkSources(GameTestHelper helper) {
        NetworkChecks.sources(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void networkLifecycle(GameTestHelper helper) {
        NetworkChecks.lifecycle(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void networkMerge(GameTestHelper helper) {
        NetworkChecks.merge(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void networkChunks(GameTestHelper helper) {
        NetworkChecks.chunks(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void creativeTab(GameTestHelper helper) {
        WireChecks.creativeTab(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void placement(GameTestHelper helper) {
        WireChecks.placement(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void bends(GameTestHelper helper) {
        WireChecks.bends(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void sharedConnector(GameTestHelper helper) {
        WireChecks.sharedConnector(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void resourceGeometry(GameTestHelper helper) {
        WireChecks.resourceGeometry(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void visiblePartsCache(GameTestHelper helper) {
        WireChecks.visiblePartsCache(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void wrappedCube(GameTestHelper helper) {
        WireChecks.wrappedCube(helper);
    }
}
