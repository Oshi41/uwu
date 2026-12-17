package o41i.uwu.api;

import o41i.uwu.api.transfer.iTransferRequest;
import o41i.uwu.api.transfer.iTransferResult;

import java.util.List;

public interface iUniStorage<T> {
    iSource<?> source();

    List<iUniStack<T>> stacks();

    iTransferResult<T> process(iTransferRequest<T> request);
}
