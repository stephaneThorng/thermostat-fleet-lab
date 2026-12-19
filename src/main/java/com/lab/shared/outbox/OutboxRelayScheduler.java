package com.lab.shared.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the relay on every instance; FOR UPDATE SKIP LOCKED keeps two instances from taking the same message, so no
 * ShedLock is needed. Off in integration tests ({@code lab.outbox.relay.enabled=false}), which call the relay.
 */
@Component
@ConditionalOnBooleanProperty(name = "lab.outbox.relay.enabled", matchIfMissing = true)
class OutboxRelayScheduler {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayScheduler.class);

    private final OutboxRelay relay;

    OutboxRelayScheduler(OutboxRelay relay) {
        this.relay = relay;
    }

    @Scheduled(fixedDelayString = "${lab.outbox.relay.fixed-delay}")
    void relayPendingMessages() {
        try {
            relay.relayPendingBatch();
        } catch (AmqpException brokerUnavailable) {
            // Expected while RabbitMQ is down: the messages stay pending and the next run retries.
            log.atWarn()
                    .setMessage("outbox relay could not publish, messages stay pending")
                    .addKeyValue("reason", brokerUnavailable.getMessage())
                    .log();
        }
    }
}
