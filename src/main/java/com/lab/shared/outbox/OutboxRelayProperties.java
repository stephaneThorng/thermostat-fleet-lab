package com.lab.shared.outbox;

import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the outbox relay ({@code lab.outbox.relay}); {@code enabled} and {@code fixed-delay} are read by
 * OutboxRelayScheduler.
 *
 * @param batchSize messages locked and published per transaction
 * @param confirmTimeout how long to wait for RabbitMQ to confirm a batch before giving up (OPER-001)
 */
@ConfigurationProperties("lab.outbox.relay")
public record OutboxRelayProperties(int batchSize, Duration confirmTimeout) {

    public OutboxRelayProperties {
        if (batchSize < 1) {
            throw new IllegalArgumentException("lab.outbox.relay.batch-size must be at least 1");
        }
        Objects.requireNonNull(confirmTimeout, "lab.outbox.relay.confirm-timeout is required");
    }
}
