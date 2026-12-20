package com.lab.fleet.adapter.in.messaging;

import org.jspecify.annotations.Nullable;

/** What every message record needs to parse its fields. */
final class Messages {

    private Messages() {}

    /** @throws IllegalArgumentException when the field is missing from the message */
    static <T> T required(@Nullable T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }
}
