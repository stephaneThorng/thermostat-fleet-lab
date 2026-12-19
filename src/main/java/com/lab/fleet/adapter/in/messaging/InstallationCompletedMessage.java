package com.lab.fleet.adapter.in.messaging;

import com.lab.fleet.application.ActivateDeviceCommand;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Fleet's reading of the InstallationCompleted contract: only the fields it needs, translated into its own model
 * (anticorruption). Fields are nullable: a message may lack them, and toCommand rejects it.
 */
record InstallationCompletedMessage(
        @Nullable UUID installationId,
        @Nullable UUID customerId,
        @Nullable String serialNumber) {

    /** Event type and routing key, as Installation publishes them: Fleet's copy of the contract. */
    static final String EVENT_TYPE = "InstallationCompleted";

    /** Parses once, at the boundary (PRAC-015): an invalid message throws IllegalArgumentException. */
    ActivateDeviceCommand toCommand() {
        return new ActivateDeviceCommand(
                new InstallationId(required(installationId, "installationId")),
                new SerialNumber(required(serialNumber, "serialNumber")),
                new CustomerId(required(customerId, "customerId")));
    }

    private static <T> T required(@Nullable T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }
}
