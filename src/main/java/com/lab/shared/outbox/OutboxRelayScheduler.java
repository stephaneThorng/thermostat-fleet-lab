package com.lab.shared.outbox;

import java.time.Clock;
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

    private final OutboxRelay relay;
    private final BrokerOutageLog outageLog;

    OutboxRelayScheduler(OutboxRelay relay, Clock clock) {
        this.relay = relay;
        this.outageLog = new BrokerOutageLog(clock);
    }

    @Scheduled(fixedDelayString = "${lab.outbox.relay.fixed-delay}")
    void relayPendingMessages() {
        try {
            outageLog.relaySucceeded(relay.relayPendingBatch());
        } catch (AmqpException brokerUnavailable) {
            // Expected while RabbitMQ is down: the messages stay pending and the next run retries.
            outageLog.relayFailed(brokerUnavailable);
        }
    }
}
