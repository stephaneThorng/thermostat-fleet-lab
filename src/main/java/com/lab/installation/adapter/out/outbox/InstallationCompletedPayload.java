package com.lab.installation.adapter.out.outbox;

import com.lab.installation.domain.event.InstallationCompleted;
import java.time.Instant;
import java.util.UUID;

/** JSON contract of InstallationCompleted, read by the Fleet context: it only changes in a compatible way. */
record InstallationCompletedPayload(UUID installationId, UUID customerId, String serialNumber, Instant completedAt) {

    static InstallationCompletedPayload of(InstallationCompleted event) {
        return new InstallationCompletedPayload(
                event.installationId().value(),
                event.customerId().value(),
                event.serialNumber().value(),
                event.completedAt());
    }
}
