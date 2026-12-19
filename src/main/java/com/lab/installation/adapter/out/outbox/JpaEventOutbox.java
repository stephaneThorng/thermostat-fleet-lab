package com.lab.installation.adapter.out.outbox;

import com.lab.installation.domain.event.InstallationCancelled;
import com.lab.installation.domain.event.InstallationCompleted;
import com.lab.installation.domain.event.InstallationEvent;
import com.lab.installation.domain.port.EventOutboxPort;
import com.lab.shared.outbox.OutboxMessage;
import com.lab.shared.outbox.OutboxMessageRepository;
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

    private final OutboxMessageRepository outboxMessages;
    private final JsonMapper jsonMapper;

    JpaEventOutbox(OutboxMessageRepository outboxMessages, JsonMapper jsonMapper) {
        this.outboxMessages = outboxMessages;
        this.jsonMapper = jsonMapper;
    }

    /** MANDATORY: without the use case transaction, the aggregate and its event could diverge. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(InstallationEvent event) {
        OutboxMessage message = switch (event) {
            case InstallationCompleted completed ->
                message(
                        completed.installationId().value(),
                        "InstallationCompleted",
                        InstallationCompletedPayload.of(completed),
                        completed.completedAt());
            case InstallationCancelled cancelled ->
                message(
                        cancelled.installationId().value(),
                        "InstallationCancelled",
                        InstallationCancelledPayload.of(cancelled),
                        cancelled.cancelledAt());
        };
        outboxMessages.save(message);
    }

    private OutboxMessage message(UUID installationId, String eventType, Object payload, Instant at) {
        return OutboxMessage.pending(
                AGGREGATE_TYPE, installationId, eventType, jsonMapper.writeValueAsString(payload), at);
    }
}
