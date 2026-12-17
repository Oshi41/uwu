package o41i.uwu.api.cap;

public interface iUniStack<T> {
    // underlying source
    T underlying();

    // max stack amount
    long max();
    // current amount
    long amount();
    // is current stack empty
    boolean isEmpty();


    long extract(long amount, boolean simulate);
    long insert(iUniStack<T> resource, long amount, boolean simulate);

    boolean same(iUniStack<? extends  T> other);

    default long extract(long amount) {
        return extract(amount, false);
    }
    default long insert(iUniStack<T> resource, long amount) {
        return insert(resource, amount, false);
    }
    default long insert(long amount, boolean simulate) {
        return this.insert(this, amount, simulate);
    }
}
