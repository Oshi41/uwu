package o41i.uwu.api.wire.transfer;

import o41i.uwu.api.cap.iUniStack;
import o41i.uwu.api.cap.iUniStorage;

import java.util.Collection;

public interface iTransferRequest<T> {
    iUniStorage<T> from();
    iUniStorage<T> to();
    Collection<iUniStack<T>> toTransfer();

    default boolean canTransfer() {
        return !this.toTransfer().isEmpty() && this.toTransfer().stream().noneMatch(iUniStack::isEmpty);
    }
}
