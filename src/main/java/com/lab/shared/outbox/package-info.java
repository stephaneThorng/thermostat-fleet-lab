/**
 * Transactional outbox: the message is stored with the aggregate, then published to RabbitMQ by the relay.
 * Named interface "outbox": the only part of the shared module that contexts may use.
 */
@NullMarked
@NamedInterface("outbox")
package com.lab.shared.outbox;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
