-- W3C traceparent of the request that produced the event (55 characters): the relay sends it with the message, so
-- that the consumer logs under the same traceId. Empty for an event produced outside any trace.
ALTER TABLE outbox_message ADD COLUMN trace_parent VARCHAR(55) NULL;
