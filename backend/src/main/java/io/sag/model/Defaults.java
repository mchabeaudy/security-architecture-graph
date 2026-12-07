package io.sag.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

final class Defaults {
    private Defaults() {}

    static <T> List<T> list(List<T> value) {
        return value == null ? List.of() : value.stream().filter(Objects::nonNull).toList();
    }

    static Map<String, String> map(Map<String, String> value) {
        if (value == null) {
            return Map.of();
        }
        Map<String, String> copy = new TreeMap<>();
        value.forEach((k, v) -> {
            if (k != null && v != null) {
                copy.put(k, v);
            }
        });
        return Collections.unmodifiableMap(copy);
    }
}
