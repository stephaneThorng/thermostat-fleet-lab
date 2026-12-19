package com.lab.shared.outbox;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Access to the outbox table: contexts add their messages, the relay (US2) reads and marks them. */
public interface OutboxMessageRepository extends JpaRepository<OutboxMessage, UUID> {}
