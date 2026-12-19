package com.lab.fleet.adapter.in.messaging;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The messages the Fleet listener has already applied, recorded in the transaction that applies them. */
@Component
class ProcessedMessages {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    ProcessedMessages(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /**
     * Records the message and says whether it is new, in one statement: a second delivery inserts nothing. Two
     * deliveries at once wait on the primary key, so only one of them is new. MANDATORY: recorded with the change it
     * stands for, or not at all.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean recordIfNew(UUID messageId) {
        int inserted = jdbc.update(
                "INSERT IGNORE INTO processed_message (message_id, processed_at) VALUES (?, ?)",
                messageId.toString(),
                LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        return inserted == 1;
    }
}
