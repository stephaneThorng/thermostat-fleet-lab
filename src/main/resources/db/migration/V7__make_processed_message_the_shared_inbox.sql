-- The table of messages already processed by Fleet becomes the inbox shared by every consumer: named like the
-- outbox it answers, and keyed by consumer too, so that two consumers of one event each apply it once. The rows
-- already there all come from Fleet's only consumer.
RENAME TABLE processed_message TO inbox_message;

ALTER TABLE inbox_message
    ADD COLUMN consumer VARCHAR(128) NOT NULL DEFAULT 'fleet.installation-completed' FIRST,
    DROP PRIMARY KEY,
    ADD PRIMARY KEY (consumer, message_id),
    RENAME INDEX idx_processed_message_processed_at TO idx_inbox_message_processed_at;

ALTER TABLE inbox_message ALTER COLUMN consumer DROP DEFAULT;
