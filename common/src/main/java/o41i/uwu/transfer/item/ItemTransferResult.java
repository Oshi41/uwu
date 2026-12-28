package o41i.uwu.transfer.item;

import net.minecraft.world.item.ItemStack;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.transfer.iTransferResult;

import java.util.List;

public record ItemTransferResult(List<iUniStack<ItemStack>> transferred,
                                 boolean isSimulating) implements iTransferResult<ItemStack> {
    public ItemTransferResult {
        transferred = List.copyOf(transferred);
    }
}
