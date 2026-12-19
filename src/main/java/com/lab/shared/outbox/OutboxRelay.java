package com.lab.shared.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageBuilderSupport;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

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
    private final Clock clock;
    private final OutboxRelayProperties properties;

    public OutboxRelay(
            OutboxMessageRepository repository,
            RabbitTemplate rabbitTemplate,
            Clock clock,
            OutboxRelayProperties properties) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
        this.clock = clock;
        this.properties = properties;
    }

    /**
     * Publishes one batch of pending messages, oldest first, and returns how many were published. The locks taken on
     * the batch are released when this transaction ends.
     *
     * @throws org.springframework.amqp.AmqpException when RabbitMQ cannot be reached or does not confirm in time: no
     *     message of the batch is marked as published
     */
    @Transactional
    public int relayPendingBatch() {
        List<OutboxMessage> batch = repository.lockPendingBatch(properties.batchSize());
        if (batch.isEmpty()) {
            return 0;
        }
        publishAndWaitForConfirms(batch);
        Instant publishedAt = clock.instant();
        batch.forEach(message -> message.markPublished(publishedAt));
        return batch.size();
    }

    /** Sends the whole batch on one channel, then waits until the broker has confirmed every message of it. */
    private void publishAndWaitForConfirms(List<OutboxMessage> batch) {
        rabbitTemplate.invoke(channel -> {
            batch.forEach(message ->
                    channel.send(OutboxRabbitConfiguration.EVENTS_EXCHANGE, message.eventType(), toAmqp(message)));
            channel.waitForConfirmsOrDie(properties.confirmTimeout().toMillis());
            return batch.size();
        });
    }

    /** The traceparent header is read by the consumer's listener, which then logs under the request's traceId. */
    private static Message toAmqp(OutboxMessage message) {
        MessageBuilderSupport<Message> amqp = MessageBuilder.withBody(
                        message.payload().getBytes(StandardCharsets.UTF_8))
                .setMessageId(message.id().toString())
                .setType(message.eventType())
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setTimestamp(Date.from(message.occurredAt()))
                .setHeader("aggregateType", message.aggregateType())
                .setHeader("aggregateId", message.aggregateId().toString());
        String traceParent = message.traceParent();
        if (traceParent != null) {
            amqp.setHeader(Outbox.TRACEPARENT, traceParent);
        }
        return amqp.build();
    }
}
