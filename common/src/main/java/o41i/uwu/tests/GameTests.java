package o41i.uwu.tests;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uwu.UwuModCommon;

public class GameTests {
    @GameTest(template = UwuModCommon.EMPTY_STRUCTURE)
    public static void dataReferenceHolder_vanillaItems(GameTestHelper helper) {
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
}
