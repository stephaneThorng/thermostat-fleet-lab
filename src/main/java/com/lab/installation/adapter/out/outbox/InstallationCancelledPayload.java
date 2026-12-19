package com.lab.installation.adapter.out.outbox;

import com.lab.installation.domain.event.InstallationCancelled;
import java.time.Instant;
import java.util.UUID;

/** JSON contract of InstallationCancelled; no consumer yet. */
record InstallationCancelledPayload(UUID installationId, UUID customerId, String serialNumber, Instant cancelledAt) {

    /** Event type and routing key: part of the contract, never derived from a class name that a rename would change. */
    static final String EVENT_TYPE = "InstallationCancelled";

    static InstallationCancelledPayload of(InstallationCancelled event) {
        return new InstallationCancelledPayload(
                event.installationId().value(),
                event.customerId().value(),
                event.serialNumber().value(),
                event.cancelledAt());
    }
}
