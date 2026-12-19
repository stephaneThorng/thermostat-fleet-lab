/**
 * Outbox transactionnelle : message stocké avec l'agrégat, puis publié vers RabbitMQ par le relais.
 * Interface nommée « outbox » : la seule partie du module shared que les contextes peuvent utiliser.
 */
@NullMarked
@NamedInterface("outbox")
package com.lab.shared.outbox;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
