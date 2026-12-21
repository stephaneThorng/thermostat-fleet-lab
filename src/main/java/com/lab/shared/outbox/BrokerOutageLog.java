package com.lab.shared.outbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;

/**
 * Logs an outage of RabbitMQ when it starts and when it ends, not at every run of the relay that fails in between: a
 * night without RabbitMQ is two lines, not 40,000. How many messages wait, and since when, is for the metrics. One per
 * instance, used by the relay scheduler only, whose runs never overlap.
 */
class BrokerOutageLog {

    private static final Logger log = LoggerFactory.getLogger(BrokerOutageLog.class);

    private final Clock clock;

    private @Nullable Instant outageStartedAt;

    BrokerOutageLog(Clock clock) {
        this.clock = clock;
    }

    void relayFailed(AmqpException cause) {
        if (outageStartedAt != null) {
            return;
        }
        outageStartedAt = clock.instant();
        log.atWarn()
                .addKeyValue("reason", cause.getMessage())
                .log("outbox relay cannot reach RabbitMQ: messages stay pending until it is back");
    }

    /**
     * Only a published message proves that RabbitMQ answers again: an empty batch may mean that the other instance holds
     * the pending messages while it tries to publish them.
     */
    void relaySucceeded(int published) {
        if (outageStartedAt == null || published == 0) {
            return;
        }
        long seconds = Duration.between(outageStartedAt, clock.instant()).toSeconds();
        outageStartedAt = null;
        log.atInfo()
                .addKeyValue("outage.seconds", seconds)
                .addKeyValue("published", published)
                .log("outbox relay reaches RabbitMQ again after {} s: pending messages are being published", seconds);
    }
}
