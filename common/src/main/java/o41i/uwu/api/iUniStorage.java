package o41i.uwu.api;

import o41i.uwu.api.transfer.iTransferResult;

import java.util.List;

public interface iUniStorage<T> {
    // current storage owner
    iSource<?> source();

    // current inventory
    List<iUniStack<T>> stacks();

    // process extraction
    iTransferResult<T> extract(List<iUniStack<T>> toExtract, boolean simulate);

    // process insertion
    iTransferResult<T> insert(List<iUniStack<T>> toInsert, boolean simulate);
}
