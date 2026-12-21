package com.lab.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** An outage of RabbitMQ logs twice, when it starts and when it ends, however many runs of the relay fail between. */
@ExtendWith(OutputCaptureExtension.class)
class BrokerOutageLogTest {

    private static final String STARTED = "outbox relay cannot reach RabbitMQ";
    private static final String ENDED = "outbox relay reaches RabbitMQ again";

    private final MovingClock clock = new MovingClock();
    private final BrokerOutageLog outageLog = new BrokerOutageLog(clock);

    @Test
    void shouldLogTheStartOfAnOutageOnceHoweverManyRunsFail(CapturedOutput output) {
        for (int run = 0; run < 30; run++) {
            outageLog.relayFailed(brokerDown());
            clock.forward(Duration.ofSeconds(2));
        }

        assertThat(occurrences(output, STARTED)).isEqualTo(1);
        assertThat(output).doesNotContain(ENDED);
    }

    @Test
    void shouldLogTheEndOfAnOutageOnceWithItsDuration(CapturedOutput output) {
        outageLog.relayFailed(brokerDown());
        clock.forward(Duration.ofSeconds(90));

        outageLog.relaySucceeded(12);
        outageLog.relaySucceeded(3);

        assertThat(occurrences(output, ENDED)).isEqualTo(1);
        assertThat(output).contains("after 90 s");
    }

    /** The other instance may hold the pending messages while it tries to publish them: an empty batch proves nothing. */
    @Test
    void shouldNotEndAnOutageOnAnEmptyBatch(CapturedOutput output) {
        outageLog.relayFailed(brokerDown());

        outageLog.relaySucceeded(0);
        outageLog.relayFailed(brokerDown());

        assertThat(output).doesNotContain(ENDED);
        assertThat(occurrences(output, STARTED)).isEqualTo(1);
    }

    @Test
    void shouldLogNothingWhileRabbitMqAnswers(CapturedOutput output) {
        outageLog.relaySucceeded(5);
        outageLog.relaySucceeded(0);

        assertThat(output).doesNotContain(STARTED).doesNotContain(ENDED);
    }

    @Test
    void shouldLogANewOutageAfterTheBrokerCameBack(CapturedOutput output) {
        outageLog.relayFailed(brokerDown());
        outageLog.relaySucceeded(1);
        outageLog.relayFailed(brokerDown());

        assertThat(occurrences(output, STARTED)).isEqualTo(2);
    }

    private static AmqpConnectException brokerDown() {
        return new AmqpConnectException(new java.net.ConnectException("Connection refused"));
    }

    private static int occurrences(CapturedOutput output, String message) {
        return output.getOut().split(message, -1).length - 1;
    }

    /** A clock the test moves forward by hand. */
    private static final class MovingClock extends Clock {

        private Instant now = Instant.parse("2026-12-21T10:00:00Z");

        void forward(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
