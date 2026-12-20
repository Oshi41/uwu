package o41i.uwu.api.data;

import java.util.function.Supplier;

public class RefHolder<T> implements Supplier<T> {
    private Supplier<T> getResult;
    private T item;

    @Override
    public T get() {
        if (this.item == null && this.getResult != null) {
            this.item = this.getResult.get();
        }

        return this.item;
    }

    public RefHolder<T> clear() {
        this.item = null;
        return this;
    }

    public RefHolder<T> with(Supplier<T> getResult) {
        this.getResult = getResult;
        return this;
    }

    public RefHolder<T> with(T item) {
        return this.with(() -> item);
    }
}
