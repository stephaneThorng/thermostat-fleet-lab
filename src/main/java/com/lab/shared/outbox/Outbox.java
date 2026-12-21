package com.lab.shared.outbox;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
    private final MeterRegistry meterRegistry;

    public Outbox(
            OutboxMessageRepository repository, Tracer tracer, Propagator propagator, MeterRegistry meterRegistry) {
        this.repository = repository;
        this.tracer = tracer;
        this.propagator = propagator;
        this.meterRegistry = meterRegistry;
    }

    /** MANDATORY: written in the transaction of the aggregate that produced the event, or not at all (ARCH-011). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String aggregateType, UUID aggregateId, String eventType, String payload, Instant occurredAt) {
        repository.save(OutboxMessage.pending(
                aggregateType, aggregateId, eventType, payload, occurredAt, currentTraceParent()));
        countOnceCommitted(eventType);
    }

    /**
     * The business metric of every context in one place: installations completed, setpoints changed... are the events
     * of that type. Counted after the commit, so that a rolled back change is not counted.
     */
    private void countOnceCommitted(String eventType) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                eventsOf(eventType).increment();
            }
        });
    }

    /**
     * Called by each context for the types it publishes, at startup: a counter born at its first event is first
     * scraped at 1, Prometheus then sees no increase and that first event is missing from the dashboard.
     */
    public void declareEventTypes(String... eventTypes) {
        for (String eventType : eventTypes) {
            eventsOf(eventType);
        }
    }

    private Counter eventsOf(String eventType) {
        return Counter.builder("lab.events")
                .description("Business events recorded, by type, once their transaction committed")
                .tag("type", eventType)
                .register(meterRegistry);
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
