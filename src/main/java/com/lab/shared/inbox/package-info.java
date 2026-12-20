/**
 * Inbox: the messages each consumer has already applied, recorded in the transaction that applies them, so that a
 * message delivered twice is applied once. The receiving side of the outbox. Named interface "inbox".
 */
@NullMarked
@NamedInterface("inbox")
package com.lab.shared.inbox;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
