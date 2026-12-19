package com.lab.shared.outbox;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Where the contexts write their events. Each message keeps the trace of the request that produced it: the relay
 * publishes it later, from another thread, and the consumer must still log under the same traceId.
 */
@Component
public class Outbox {

    static final String TRACEPARENT = "traceparent";

    private final OutboxMessageRepository repository;
    private final Tracer tracer;
    private final Propagator propagator;

    public Outbox(OutboxMessageRepository repository, Tracer tracer, Propagator propagator) {
        this.repository = repository;
        this.tracer = tracer;
        this.propagator = propagator;
    }

    /** MANDATORY: written in the transaction of the aggregate that produced the event, or not at all (ARCH-011). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String aggregateType, UUID aggregateId, String eventType, String payload, Instant occurredAt) {
        repository.save(OutboxMessage.pending(
                aggregateType, aggregateId, eventType, payload, occurredAt, currentTraceParent()));
    }

    private @Nullable String currentTraceParent() {
        Span span = tracer.currentSpan();
        if (span == null) {
            return null;
        }
        Map<String, String> headers = new HashMap<>();
        propagator.inject(span.context(), headers, Map::put);
        return headers.get(TRACEPARENT);
    }
}
