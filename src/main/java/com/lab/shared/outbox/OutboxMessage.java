package com.lab.shared.outbox;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** Un événement en attente de publication, écrit dans la transaction de l'agrégat qui l'a produit. */
@Entity
@Table(name = "outbox_message")
public class OutboxMessage {

    /** Identifiant du message, repris comme messageId par le relais pour l'idempotence du consommateur. */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private @Nullable UUID id;

    private String aggregateType;
    private UUID aggregateId;
    private String eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    private String payload;

    private Instant occurredAt;
    private @Nullable Instant publishedAt;

    /** Réservé à JPA. */
    protected OutboxMessage() {}

    private OutboxMessage(
            String aggregateType, UUID aggregateId, String eventType, String payload, Instant occurredAt) {
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.payload = payload;
        this.occurredAt = occurredAt;
    }

    /** Un message pas encore publié ; le payload est le JSON de l'événement, déjà traduit par le contexte. */
    public static OutboxMessage pending(
            String aggregateType, UUID aggregateId, String eventType, String payload, Instant occurredAt) {
        return new OutboxMessage(aggregateType, aggregateId, eventType, payload, occurredAt);
    }

    public @Nullable UUID id() {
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
}
