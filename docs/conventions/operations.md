# Operations and resilience

How the code behaves in production: calls to other systems, memory, caches, logs. Read before adding an outbound
call, a cache, an in-memory store or a log.

### OPER-001 — Every outbound call has a timeout and a bounded retry policy
**MUST.** A call to another system (database, HTTP API, language model, queue) has an explicit timeout. Retries are
bounded, use exponential backoff with jitter, and apply only to transient errors of idempotent operations (PRAC-016). A
dependency that keeps failing is isolated by a circuit breaker. These policies come from the repository's resilience
library or the client's own settings, applied in the code that makes the call or as a wrapper of its interface; never as
a hand-written loop.
*Why:* a slow dependency without a timeout exhausts the threads; unbounded retries turn an outage into an overload.
*Checked by:* review.

### OPER-002 — Every in-process store is bounded
**SHOULD.** A map, cache, queue or conversation memory held in the process has a maximum size and an expiry. Nothing
grows without bound with the number of users, sessions or messages.
*Why:* an unbounded map is a memory leak that waits for traffic.
*Checked by:* review.

### OPER-003 — A cache is a bounded decorator with a complete key and a stated freshness
**SHOULD.** A cache wraps an interface (PRAC-009), is bounded (OPER-002), is, built with the repository's cache library.
Its key holds everything that changes the result, tenant and language included, so that one tenant never reads
another's data. Its freshness is stated: an expiry, or an invalidation on every write it depends on. Cache only
what has been measured as slow or expensive.
*Why:* an incomplete key leaks data between tenants; a cache without freshness serves stale data forever.
*Checked by:* review.

### OPER-004 — Logs are structured and carry a correlation identifier
**SHOULD.** Log entries are structured (key-value or JSON). Every entry written while handling one request, message or
job carries the same correlation identifier, set once at the inbound boundary and passed on to outbound calls when
the protocol allows. An event stored for later publication (ARCH-011) keeps the trace context of the request that
produced it, and the publisher sends it with the message, so that the consumer continues the same trace. An entry
about a business object carries its identifier under a stable key named after it (`order.id`), the same in every
entry. PRAC-007 applies to every field.
*Why:* following one conversation through the logs takes one search, even when it crosses a queue.
*Checked by:* a test that sends a request with a trace context and finds it on the event it produced, review.
