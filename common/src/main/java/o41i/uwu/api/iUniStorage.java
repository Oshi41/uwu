package o41i.uwu.api;

import o41i.uwu.api.transfer.iTransferRequest;
import o41i.uwu.api.transfer.iTransferResult;

import java.util.List;
import java.util.stream.Stream;

public interface iUniStorage<T> {
    // current storage owner
    iSource<?> source();

    // last transfer records with was sent by current storage
    Stream<iTransferResult<T>> sent();

    // last transfer records with was received by current storage
    Stream<iTransferResult<T>> received();

    // current inventory
    List<iUniStack<T>> stacks();

    // process transfer request
    iTransferResult<T> process(iTransferRequest<T> request);
}
