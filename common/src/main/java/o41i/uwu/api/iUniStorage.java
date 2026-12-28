package o41i.uwu.api;

import o41i.uwu.api.transfer.iTransferResult;
import o41i.uwu.api.transfer.iWireResource;

import java.util.List;

public interface iUniStorage<T> {
    // The resource category this storage contains, for example item or fluid.
    iWireResource<T> resource();

    // current inventory
    List<iUniStack<T>> stacks();

    // process extraction
    iTransferResult<T> extract(List<iUniStack<T>> toExtract, boolean simulate);

    // process insertion
    iTransferResult<T> insert(List<iUniStack<T>> toInsert, boolean simulate);
}
