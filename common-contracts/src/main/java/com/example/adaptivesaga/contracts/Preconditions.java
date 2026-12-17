package com.example.adaptivesaga.contracts;

import java.util.List;
import java.util.Objects;

/** Argument checks used by contract records, so that an invalid message cannot be constructed. */
public final class Preconditions {

    private Preconditions() {}

    public static <T> T notNull(T value, String name) {
        return Objects.requireNonNull(value, () -> name + " must not be null");
    }

    public static String notBlank(String value, String name) {
        notNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    public static String notBlank(String value, String name, int maxLength) {
        notBlank(value, name);
        if (value.length() > maxLength) {
            throw new IllegalArgumentException(name + " must be at most " + maxLength + " characters");
        }
        return value;
    }

    public static <T> List<T> notEmpty(List<T> values, String name) {
        notNull(values, name);
        if (values.isEmpty()) {
            throw new IllegalArgumentException(name + " must not be empty");
        }
        return List.copyOf(values);
    }
}
