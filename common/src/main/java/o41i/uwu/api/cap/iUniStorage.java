package o41i.uwu.api.cap;

import java.util.Collection;

public interface iUniStorage<T> {
    iSource<?> source();
    Collection<iUniStack<T>> inventory();
}
