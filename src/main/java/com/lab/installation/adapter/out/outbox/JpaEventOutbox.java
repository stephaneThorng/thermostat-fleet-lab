package com.lab.installation.adapter.out.outbox;

import com.lab.installation.domain.event.InstallationCancelled;
import com.lab.installation.domain.event.InstallationCompleted;
import com.lab.installation.domain.event.InstallationEvent;
import com.lab.installation.domain.port.EventOutboxPort;
import com.lab.shared.outbox.Outbox;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes each event of the context into the outbox table. The JSON is a published contract: it comes from a dedicated
 * record, never from the domain event as is (ARCH-004), and the type is a stable name, not a class name.
 */
@Component
class JpaEventOutbox implements EventOutboxPort {

    static final String AGGREGATE_TYPE = "Installation";

    private final Outbox outbox;
    private final JsonMapper jsonMapper;

    JpaEventOutbox(Outbox outbox, JsonMapper jsonMapper) {
        this.outbox = outbox;
        this.jsonMapper = jsonMapper;
        outbox.declareEventTypes(InstallationCompletedPayload.EVENT_TYPE, InstallationCancelledPayload.EVENT_TYPE);
    }

    /** MANDATORY: without the use case transaction, the aggregate and its event could diverge. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(InstallationEvent event) {
        switch (event) {
            case InstallationCompleted completed ->
                append(
                        completed.installationId().value(),
                        InstallationCompletedPayload.EVENT_TYPE,
                        InstallationCompletedPayload.of(completed),
                        completed.completedAt());
            case InstallationCancelled cancelled ->
                append(
                        cancelled.installationId().value(),
                        InstallationCancelledPayload.EVENT_TYPE,
                        InstallationCancelledPayload.of(cancelled),
                        cancelled.cancelledAt());
        }
    }

    private void append(UUID installationId, String eventType, Object payload, Instant occurredAt) {
        outbox.append(AGGREGATE_TYPE, installationId, eventType, jsonMapper.writeValueAsString(payload), occurredAt);
    }
}
