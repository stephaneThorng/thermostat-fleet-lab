-- US4: the debounce reads the date of the last command from the database, so that it holds across instances.
ALTER TABLE device ADD COLUMN last_command_at DATETIME(6) NULL;

-- The purge of processed messages deletes by age: without this index it would scan the whole table.
CREATE INDEX idx_processed_message_processed_at ON processed_message (processed_at);
