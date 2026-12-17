package o41i.uwu.api.cap;

import java.util.Collection;
import java.util.List;

public interface iUniStorage<T> {
    iSource<?> source();
    List<iUniStack<T>> inventory();
}
