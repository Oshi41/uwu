package o41i.uwu.api.transfer;

import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;

import java.util.List;

public interface iTransferRequest<T> {
    // sender
    iUniStorage<T> from();

    // receiver
    iUniStorage<T> to();

    // imaginary transaction
    boolean isSimulating();

    // Amount of resources we plan to transmitter
    List<iUniStack<T>> scheduled();

    // called when this stack fully transmitted to new inventory
    void confirm(iUniStack<T> stack);
}
