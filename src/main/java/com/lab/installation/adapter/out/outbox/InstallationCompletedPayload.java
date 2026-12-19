package com.lab.installation.adapter.out.outbox;

import com.lab.installation.domain.event.InstallationCompleted;
import java.time.Instant;
import java.util.UUID;

/** JSON contract of InstallationCompleted, read by the Fleet context: it only changes in a compatible way. */
record InstallationCompletedPayload(UUID installationId, UUID customerId, String serialNumber, Instant completedAt) {

    /** Event type and routing key: part of the contract, never derived from a class name that a rename would change. */
    static final String EVENT_TYPE = "InstallationCompleted";

    static InstallationCompletedPayload of(InstallationCompleted event) {
        return new InstallationCompletedPayload(
                event.installationId().value(),
                event.customerId().value(),
                event.serialNumber().value(),
                event.completedAt());
    }
}
