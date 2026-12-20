package com.lab.shared.inbox;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes a consumer idempotent (PRAC-016): RabbitMQ delivers at least once, the inbox turns it into once in effect. A
 * technical mechanism, not a business rule: the domain does not know what a messageId is.
 */
@Component
public class Inbox {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    Inbox(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /**
     * Records the message for this consumer and says whether it is new, in one statement: a second delivery inserts
     * nothing. Two deliveries at once wait on the primary key, so only one of them is new. MANDATORY: recorded with
     * the change it stands for, or not at all.
     *
     * @param consumer who applies the message, such as its queue: two consumers of one event each apply it once
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean recordIfNew(String consumer, UUID messageId) {
        int inserted = jdbc.update(
                "INSERT IGNORE INTO inbox_message (consumer, message_id, processed_at) VALUES (?, ?, ?)",
                consumer,
                messageId.toString(),
                LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        return inserted == 1;
    }
}
