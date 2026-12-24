package o41i.uwu.api.config;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

public class ConfigKey implements Comparable<ConfigKey> {
    private final List<String> _parts = new ArrayList<>();

    private ConfigKey(String key) {
        this._parts.add(key);
    }
    private ConfigKey(Collection<String> parents, String key) {
        this._parts.addAll(parents);
        this._parts.add(key);
    }

    public String getKey() {
        return this._parts.getLast();
    }

    public String getFullKey() {
        return String.join(".", this._parts);
    }

    public String indentation(String perStep) {
        var size = this._parts.size();

        if (size <= 1)
            return "";

        if (size == 2)
            return perStep;

        return perStep.repeat(size);
    }

    public ConfigKey makeChild(String key) {
        return new ConfigKey(this._parts, key);
    }
    public static ConfigKey root(String key) {
        return new ConfigKey(key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this._parts);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof ConfigKey k && Objects.equals(this._parts, k._parts);
    }

    @Override
    public int compareTo(@NotNull ConfigKey o) {
        int depthComparison = Integer.compare(this._parts.size(), o._parts.size());
        if (depthComparison != 0) {
            return depthComparison;
        }

        for (int i = 0; i < this._parts.size(); i++) {
            var compare = this._parts.get(i).compareTo(o._parts.get(i));
            if (compare != 0) {
                return compare;
            }
        }

        return 0;
    }
}
