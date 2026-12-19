package com.lab.shared.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Publishes pending outbox messages to RabbitMQ, at least once: a batch is locked, published, confirmed by the
 * broker, then marked as published, all in one transaction. If RabbitMQ is down or refuses, the transaction rolls
 * back and the messages stay pending for the next run. A crash between the confirm and the commit publishes them
 * again: consumers are idempotent on the messageId (US3).
 */
@Component
public class OutboxRelay {

    private final OutboxMessageRepository repository;
    private final RabbitTemplate rabbitTemplate;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final OutboxRelayProperties properties;

    public OutboxRelay(
            OutboxMessageRepository repository,
            RabbitTemplate rabbitTemplate,
            PlatformTransactionManager transactionManager,
            Clock clock,
            OutboxRelayProperties properties) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.properties = properties;
    }

    /**
     * Publishes one batch of pending messages, oldest first, and returns how many were published.
     *
     * @throws org.springframework.amqp.AmqpException when RabbitMQ cannot be reached or does not confirm in time: no
     *     message of the batch is marked as published
     */
    public int relayPendingBatch() {
        return Objects.requireNonNull(transactionTemplate.execute(status -> {
            List<OutboxMessage> batch = repository.lockPendingBatch(properties.batchSize());
            if (batch.isEmpty()) {
                return 0;
            }
            publishAndWaitForConfirms(batch);
            Instant publishedAt = clock.instant();
            batch.forEach(message -> message.markPublished(publishedAt));
            return batch.size();
        }));
    }

    private void publishAndWaitForConfirms(List<OutboxMessage> batch) {
        rabbitTemplate.invoke(operations -> {
            batch.forEach(message -> operations.send(
                    OutboxRabbitConfiguration.EVENTS_EXCHANGE, message.eventType(), toAmqpMessage(message)));
            operations.waitForConfirmsOrDie(properties.confirmTimeout().toMillis());
            return batch.size();
        });
    }

    private static Message toAmqpMessage(OutboxMessage message) {
        MessageProperties amqp = new MessageProperties();
        amqp.setMessageId(Objects.requireNonNull(message.id(), "a stored message has an id")
                .toString());
        amqp.setType(message.eventType());
        amqp.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        amqp.setContentEncoding(StandardCharsets.UTF_8.name());
        amqp.setTimestamp(Date.from(message.occurredAt()));
        amqp.setHeader("aggregateType", message.aggregateType());
        amqp.setHeader("aggregateId", message.aggregateId().toString());
        return new Message(message.payload().getBytes(StandardCharsets.UTF_8), amqp);
    }
}
