package com.lab.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** US2 against real MariaDB and RabbitMQ: publication, broker down, two instances. */
@IntegrationTest
class OutboxRelayTest {

    /** An event no context listens to: the relay is generic, and Fleet's listener must not consume these messages. */
    private static final String EVENT_TYPE = "SomethingHappened";

    private static final String PAYLOAD = "{\"somethingId\": \"0f8fad5b-d9cb-469f-a165-70867728950e\"}";

    @Autowired
    private OutboxRelay relay;

    @Autowired
    private OutboxMessageRepository repository;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private Clock clock;

    @Autowired
    private OutboxRelayProperties properties;

    private final Queue subscriber = new AnonymousQueue();

    /** Binds to the exchange the application declares: the test fails if it stops declaring it. */
    @BeforeEach
    void subscribeToEveryEvent() {
        repository.deleteAll();
        amqpAdmin.declareQueue(subscriber);
        amqpAdmin.declareBinding(BindingBuilder.bind(subscriber)
                .to(new TopicExchange(OutboxRabbitConfiguration.EVENTS_EXCHANGE))
                .with("#"));
    }

    @AfterEach
    void unsubscribe() {
        amqpAdmin.deleteQueue(subscriber.getName());
    }

    @Test
    void shouldPublishAPendingMessageWithItsIdThenMarkItPublished() {
        UUID id = savePending();

        int published = relay.relayPendingBatch();

        assertThat(published).isEqualTo(1);
        Message received = receive();
        MessageProperties messageProperties = received.getMessageProperties();
        assertThat(messageProperties.getMessageId()).isEqualTo(id.toString());
        assertThat(messageProperties.getType()).isEqualTo(EVENT_TYPE);
        assertThat(messageProperties.getReceivedRoutingKey()).isEqualTo(EVENT_TYPE);
        assertThat(new String(received.getBody(), StandardCharsets.UTF_8)).contains("0f8fad5b");
        assertThat(publishedAt(id)).isNotNull();
    }

    @Test
    void shouldSendTheTraceOfTheRequestThatProducedTheEvent() {
        String traceParent = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";
        savePending(traceParent);

        relay.relayPendingBatch();

        assertThat(receive().getMessageProperties().<String>getHeader("traceparent"))
                .isEqualTo(traceParent);
    }

    @Test
    void shouldNotPublishAMessageTwice() {
        savePending();
        relay.relayPendingBatch();

        int publishedAgain = relay.relayPendingBatch();

        assertThat(publishedAgain).isZero();
    }

    @Test
    void shouldKeepMessagesPendingWhileRabbitMqIsDownThenPublishThemWhenItIsBack() {
        UUID id = savePending();
        OutboxRelay relayWithBrokerDown =
                new OutboxRelay(repository, new RabbitTemplate(unreachableBroker()), clock, properties);

        // Built by hand, so without Spring's proxy: the test opens the transaction the proxy would open.
        assertThatThrownBy(() -> inTransaction(relayWithBrokerDown::relayPendingBatch))
                .isInstanceOf(AmqpConnectException.class);
        assertThat(publishedAt(id)).isNull();

        assertThat(relay.relayPendingBatch()).isEqualTo(1);
        assertThat(receive().getMessageProperties().getMessageId()).isEqualTo(id.toString());
    }

    @Test
    void shouldSkipMessagesLockedByTheRelayOfAnotherInstance() throws Exception {
        savePending();
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch released = new CountDownLatch(1);
        ExecutorService otherInstance = Executors.newSingleThreadExecutor();
        Future<?> otherRelay = otherInstance.submit(() -> inTransaction(() -> {
            assertThat(repository.lockPendingBatch(10)).hasSize(1);
            locked.countDown();
            awaitOrFail(released);
        }));
        try {
            assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

            assertThat(relay.relayPendingBatch()).isZero();
        } finally {
            released.countDown();
            otherRelay.get(10, TimeUnit.SECONDS);
            otherInstance.shutdown();
        }
        assertThat(relay.relayPendingBatch()).isEqualTo(1);
    }

    private UUID savePending() {
        return savePending(null);
    }

    private UUID savePending(@Nullable String traceParent) {
        OutboxMessage message = OutboxMessage.pending(
                "Installation",
                UUID.randomUUID(),
                EVENT_TYPE,
                PAYLOAD,
                Instant.parse("2026-12-22T11:30:00Z"),
                traceParent);
        repository.save(message);
        return message.id();
    }

    private void inTransaction(Runnable work) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> work.run());
    }

    private Message receive() {
        Message message = rabbitTemplate.receive(subscriber.getName(), 5_000);
        assertThat(message).as("message received from lab.events").isNotNull();
        return Objects.requireNonNull(message);
    }

    private @Nullable Instant publishedAt(UUID id) {
        return repository.findById(id).orElseThrow().publishedAt();
    }

    private static CachingConnectionFactory unreachableBroker() {
        CachingConnectionFactory factory = new CachingConnectionFactory("localhost", 1);
        factory.setConnectionTimeout(1_000);
        return factory;
    }

    private static void awaitOrFail(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("the test never released the lock");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }
}
