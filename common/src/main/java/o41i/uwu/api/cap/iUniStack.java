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

    // can shrink this stack
    boolean canShrink();
    // how much stack was shrunk
    long shrink(long amount);

    // can grow this stack
    boolean canGrow();
    // how much stack was grown
    long grow(long amount);
}
