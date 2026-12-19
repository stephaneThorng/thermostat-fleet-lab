package com.lab.shared.outbox;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** An event waiting to be published, written in the transaction of the aggregate that produced it. */
@Entity
@Table(name = "outbox_message")
// Hibernate fills the fields by reflection right after the JPA constructor: they are never null once loaded.
@SuppressWarnings("NotNullFieldNotInitialized")
public class OutboxMessage {

    /** Message identifier, sent as messageId by the relay so that the consumer can be idempotent. */
    @Id
    private UUID id;

    private String aggregateType;
    private UUID aggregateId;
    private String eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    private String payload;

    private Instant occurredAt;
    private @Nullable Instant publishedAt;

    /** W3C traceparent of the request that produced the event; null when it was produced outside any trace. */
    private @Nullable String traceParent;

    /** For JPA only. */
    protected OutboxMessage() {}

    private OutboxMessage(
            String aggregateType,
            UUID aggregateId,
            String eventType,
            String payload,
            Instant occurredAt,
            @Nullable String traceParent) {
        this.id = UUID.randomUUID();
        this.traceParent = traceParent;
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.payload = payload;
        this.occurredAt = occurredAt;
    }

    /** A message not yet published; the payload is the event JSON, already translated by the context. */
    public static OutboxMessage pending(
            String aggregateType,
            UUID aggregateId,
            String eventType,
            String payload,
            Instant occurredAt,
            @Nullable String traceParent) {
        return new OutboxMessage(aggregateType, aggregateId, eventType, payload, occurredAt, traceParent);
    }

    public UUID id() {
        return id;
    }

    public String aggregateType() {
        return aggregateType;
    }

    public UUID aggregateId() {
        return aggregateId;
    }

    public String eventType() {
        return eventType;
    }

    public String payload() {
        return payload;
    }

    public Instant occurredAt() {
        return occurredAt;
    }

    public @Nullable Instant publishedAt() {
        return publishedAt;
    }

    public @Nullable String traceParent() {
        return traceParent;
    }

    /** Called by the relay once RabbitMQ has confirmed the message. */
    void markPublished(Instant at) {
        this.publishedAt = at;
    }
}
