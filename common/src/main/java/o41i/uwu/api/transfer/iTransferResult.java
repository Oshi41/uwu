package o41i.uwu.api.transfer;

import o41i.uwu.api.iSource;
import o41i.uwu.api.iUniStack;

import java.util.List;

public interface iTransferResult<T> {
    iSource<?> from();
    iSource<?> to();
    List<iUniStack<T>> transferred();
    boolean isSimulating();
    default boolean isSuccessful() {
        var stacks = this.transferred();
        return !stacks.isEmpty() && stacks.stream().anyMatch(x -> !x.isEmpty());
    }
}
