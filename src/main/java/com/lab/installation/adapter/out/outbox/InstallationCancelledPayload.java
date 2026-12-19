package com.lab.installation.adapter.out.outbox;

import com.lab.installation.domain.event.InstallationCancelled;
import java.time.Instant;
import java.util.UUID;

/** JSON contract of InstallationCancelled; no consumer yet. */
record InstallationCancelledPayload(UUID installationId, UUID customerId, String serialNumber, Instant cancelledAt) {

    static InstallationCancelledPayload of(InstallationCancelled event) {
        return new InstallationCancelledPayload(
                event.installationId().value(),
                event.customerId().value(),
                event.serialNumber().value(),
                event.cancelledAt());
    }
}
