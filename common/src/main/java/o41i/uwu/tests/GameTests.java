package o41i.uwu.tests;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uwu.UwuModCommon;

import java.util.stream.Collectors;

public class GameTests {
    @GameTest(template = UwuModCommon.EMPTY_STRUCTURE)
    public void dataReferenceHolder_vanillaItems(GameTestHelper helper) {
        var chestItem = Items.CHEST;
        var id = BuiltInRegistries.ITEM.getKey(chestItem);
        var chestItemRef = UwuModCommon.Registries.ITEM.get(id);
        helper.assertValueEqual(chestItemRef.get(), chestItem, "Chest item are not equal");

        var chestBlock = Blocks.CHEST;
        id = BuiltInRegistries.BLOCK.getKey(chestBlock);
        var chestBlockRef = UwuModCommon.Registries.BLOCK.get(id);
        helper.assertValueEqual(chestBlockRef.get(), chestBlock, "Chest block are not equal");


        var chestEntity = BlockEntityType.CHEST;
        id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(chestEntity);
        var chestEntityRef = UwuModCommon.Registries.BLOCK_ENTITY_TYPE.get(id);
        helper.assertValueEqual(chestEntityRef.get(), chestEntity, "Chest entity are not equal");

        helper.succeed();
    }

    @GameTest(template = UwuModCommon.EMPTY_STRUCTURE)
    public void dataReferenceHolder_customItems(GameTestHelper helper) {

        helper.assertTrue(UwuModCommon.DataRef.ITEM_WIRE.get() != null, "Item Wire was not registered");
        var tab = UwuModCommon.DataRef.MAIN_TAB.get();

        helper.assertTrue(tab != null, "Main creative tab is not registered");
        helper.assertValueEqual(
                tab.getIconItem().getItem(),
                UwuModCommon.DataRef.ITEM_WIRE.get(),
                "Creative tab must have Item Wire icon");

        var missingItems = BuiltInRegistries.ITEM
                .entrySet()
                .stream()
                .filter(x -> x.getKey().location().getNamespace().equals(UwuModCommon.MOD_ID))
                .map(x -> x.getKey().location())
                .collect(Collectors.toSet());

        // The game test server never opens the creative inventory to populate the tab.
        var level = helper.getLevel();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), false, level.registryAccess()));
        var placedInCreativeTab = tab.getDisplayItems().stream().map(x -> BuiltInRegistries.ITEM.getKey(x.getItem()))
                .collect(Collectors.toSet());

        missingItems.removeAll(placedInCreativeTab);
        if (!missingItems.isEmpty())
            helper.fail("Missing items in creative tab: " + missingItems);

        helper.succeed();
    }
}
