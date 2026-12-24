package o41i.uwu.api.config;

import java.io.Writer;
import java.util.Properties;

public interface iSaved {
    void load(Properties properties);

    void save(Writer writer);

    boolean isDirty();
}
