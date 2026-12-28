package o41i.uwu.transfer;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import o41i.uwu.transfer.fluid.FluidKey;
import o41i.uwu.transfer.fluid.FluidTransferResult;
import o41i.uwu.transfer.fluid.FluidUniStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class FluidValueTest {
    @Test
    void keyDefensivelyCopiesForgeTag() {
        var tag = new CompoundTag();
        tag.putInt("value", 1);
        var key = new FluidKey(null, DataComponentPatch.EMPTY, tag);
        tag.putInt("value", 2);
        key.forgeTag().putInt("value", 3);
        assertEquals(1, key.forgeTag().getInt("value"));
        assertEquals(key, new FluidKey(null, DataComponentPatch.EMPTY, key.forgeTag()));
    }

    @Test
    void resultsAreImmutableAndKeepLongAmounts() {
        var key = new FluidKey(null, DataComponentPatch.EMPTY);
        var stack = new FluidUniStack(key, (long) Integer.MAX_VALUE + 1);
        var transferred = new ArrayList<o41i.uwu.api.iUniStack<FluidKey>>();
        transferred.add(stack);
        var result = new FluidTransferResult(transferred, true);
        transferred.clear();
        assertEquals((long) Integer.MAX_VALUE + 1, result.transferred().getFirst().amount());
        assertTrue(result.isSimulating());
        assertThrows(UnsupportedOperationException.class, () -> result.transferred().clear());
    }
}