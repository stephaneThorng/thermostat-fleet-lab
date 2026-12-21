package com.lab.shared.outbox;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * The messages waiting for RabbitMQ, read from the outbox at every scrape: how many, and how old the oldest is. The
 * alert watches the age: a few pending messages are normal, one pending for more than 2 minutes is not. Both
 * instances report the same table: Grafana takes the max, not the sum.
 */
@Component
class OutboxMetrics implements MeterBinder {

    private final OutboxMessageRepository repository;
    private final Clock clock;

    OutboxMetrics(OutboxMessageRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("lab.outbox.pending", repository, OutboxMessageRepository::countByPublishedAtIsNull)
                .description("Messages of the outbox not yet published to RabbitMQ")
                .baseUnit("messages")
                .register(registry);
        Gauge.builder("lab.outbox.oldest.pending.age", this, OutboxMetrics::oldestPendingAgeInSeconds)
                .description("Age of the oldest message not yet published to RabbitMQ, 0 when none waits")
                .baseUnit("seconds")
                .register(registry);
    }

    private double oldestPendingAgeInSeconds() {
        Instant oldest = repository.oldestPendingOccurredAt();
        return oldest == null ? 0 : Duration.between(oldest, clock.instant()).toSeconds();
    }
}
