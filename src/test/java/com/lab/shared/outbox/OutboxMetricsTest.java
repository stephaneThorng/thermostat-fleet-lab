package com.lab.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.IntegrationTest;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The business metrics read from the outbox: every event recorded, by type (installations completed, setpoints
 * changed...), and the messages waiting for RabbitMQ, with the age of the oldest one for the alert.
 */
@IntegrationTest
class OutboxMetricsTest {

    @Autowired
    private Outbox outbox;

    @Autowired
    private MeterRegistry registry;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @BeforeEach
    @AfterEach
    void publishEveryPendingMessage() {
        jdbc.update("UPDATE outbox_message SET published_at = CURRENT_TIMESTAMP(6) WHERE published_at IS NULL");
    }

    /**
     * A counter born at its first event is first scraped at 1: Prometheus sees no increase and the first event is
     * lost. Each context declares the types it publishes at startup, so every counter starts from 0.
     */
    @Test
    void shouldPublishEveryEventTypeFromStartupSoThatTheFirstEventCounts() {
        assertThat(registry.find("lab.events").counters())
                .extracting(counter -> counter.getId().getTag("type"))
                .contains(
                        "InstallationCompleted",
                        "InstallationCancelled",
                        "DeviceActivated",
                        "SetpointChanged",
                        "DeviceStatusChanged");
    }

    @Test
    void shouldCountAnEventByTypeOnceItsTransactionCommits() {
        double before = eventsOf("MetricsCommitted");

        inTransaction(() -> append("MetricsCommitted", clock.instant()));

        assertThat(eventsOf("MetricsCommitted")).isEqualTo(before + 1);
    }

    @Test
    void shouldNotCountAnEventWhoseTransactionRolledBack() {
        double before = eventsOf("MetricsRolledBack");

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            append("MetricsRolledBack", clock.instant());
            status.setRollbackOnly();
        });

        assertThat(eventsOf("MetricsRolledBack")).isEqualTo(before);
    }

    @Test
    void shouldMeasureThePendingMessagesAndTheAgeOfTheOldest() {
        inTransaction(() -> {
            append("MetricsPending", clock.instant().minus(Duration.ofMinutes(3)));
            append("MetricsPending", clock.instant().minus(Duration.ofSeconds(10)));
        });

        assertThat(registry.get("lab.outbox.pending").gauge().value()).isEqualTo(2);
        assertThat(registry.get("lab.outbox.oldest.pending.age").gauge().value())
                .isBetween(180.0, 240.0);
    }

    @Test
    void shouldReportNothingPendingOnceEverythingIsPublished() {
        assertThat(registry.get("lab.outbox.pending").gauge().value()).isZero();
        assertThat(registry.get("lab.outbox.oldest.pending.age").gauge().value())
                .isZero();
    }

    private void append(String eventType, Instant occurredAt) {
        outbox.append("Test", UUID.randomUUID(), eventType, "{}", occurredAt);
    }

    private void inTransaction(Runnable work) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> work.run());
    }

    private double eventsOf(String type) {
        var counter = registry.find("lab.events").tag("type", type).counter();
        return counter == null ? 0 : counter.count();
    }
}
