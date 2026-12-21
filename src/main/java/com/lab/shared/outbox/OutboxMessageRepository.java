package com.lab.shared.outbox;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Access to the outbox table: contexts add their messages, the relay reads and marks them. */
public interface OutboxMessageRepository extends JpaRepository<OutboxMessage, UUID> {

    /**
     * Locks up to {@code limit} pending messages, oldest first, until the transaction ends. Rows already locked by
     * another instance's relay are skipped instead of waited for, so two relays never publish the same message.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    @Query(value = """
                    SELECT * FROM outbox_message
                    WHERE published_at IS NULL
                    ORDER BY occurred_at
                    LIMIT :limit
                    FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    List<OutboxMessage> lockPendingBatch(@Param("limit") int limit);

    /** For the metrics: both read the idx_outbox_message_pending index, cheap at every scrape. */
    long countByPublishedAtIsNull();

    @Query("SELECT MIN(m.occurredAt) FROM OutboxMessage m WHERE m.publishedAt IS NULL")
    @Nullable
    Instant oldestPendingOccurredAt();
}
