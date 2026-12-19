package com.lab.shared.outbox;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accès à la table outbox : les contextes y ajoutent leurs messages, le relais (US2) les lit et les marque. */
public interface OutboxMessageRepository extends JpaRepository<OutboxMessage, UUID> {}
