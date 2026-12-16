package o41i.uwu.api.wire.upgrades;

import o41i.uwu.api.cap.iUniStack;
import o41i.uwu.api.cap.iUniStorage;
import o41i.uwu.api.wire.iWireNetwork;
import o41i.uwu.api.wire.transfer.iTransfer;
import o41i.uwu.api.wire.transfer.iTransferRequest;

import java.util.Collection;

public interface iWireFilter<T> {
    // search for items from that inventory which is suitable for filter
    Collection<iUniStack<T>> find(iUniStorage<T> source, iWireNetwork network);

    // handles transfer request
    default void handle(iTransferRequest<T> req) {

    }

    // execute actions after transfer
    default void after(iTransfer<T> transfer) {

    }
}
