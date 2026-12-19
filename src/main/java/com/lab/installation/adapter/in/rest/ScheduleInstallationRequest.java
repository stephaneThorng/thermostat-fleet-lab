package com.lab.installation.adapter.in.rest;

import com.lab.installation.application.ScheduleInstallationCommand;
import com.lab.installation.domain.model.Address;
import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Les champs sont nullables : le client peut les omettre, et toCommand refuse ce qui manque (400). */
record ScheduleInstallationRequest(
        @Nullable UUID customerId,
        @Nullable String street,
        @Nullable String postalCode,
        @Nullable String city,
        @Nullable String serialNumber,
        @Nullable Instant scheduledAt) {

    /** Analyse une seule fois, à la frontière (PRAC-015) : une valeur invalide lève IllegalArgumentException. */
    ScheduleInstallationCommand toCommand() {
        return new ScheduleInstallationCommand(
                new CustomerId(required(customerId, "customerId")),
                new Address(required(street, "street"), required(postalCode, "postalCode"), required(city, "city")),
                new SerialNumber(required(serialNumber, "serialNumber")),
                required(scheduledAt, "scheduledAt"));
    }

    private static <T> T required(@Nullable T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }
}
