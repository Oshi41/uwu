package o41i.uwu.transfer.fluid;

import o41i.uwu.api.iUniStack;
import o41i.uwu.api.transfer.iTransferResult;

import java.util.List;

public record FluidTransferResult(List<iUniStack<FluidKey>> transferred,
                                  boolean isSimulating) implements iTransferResult<FluidKey> {
    public FluidTransferResult {
        transferred = List.copyOf(transferred);
    }
}