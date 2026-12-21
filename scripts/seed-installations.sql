-- For the slow query exercise: 2 million completed installations, so that a search on a column without an index has
-- to read the whole table. Their serial numbers, VT-9xxxxxxx, stay apart from the ones created through the API, and
-- the Fleet context never sees them: no device, no event, nothing for the status synchronization to call.
-- Run (PowerShell), about 3 minutes:
--   Get-Content -Raw scripts/seed-installations.sql | docker compose exec -T mariadb sh -c 'mariadb -u"$MARIADB_USER" -p"$MARIADB_PASSWORD" "$MARIADB_DATABASE"'
-- Remove them afterwards: DELETE FROM installation WHERE serial_number LIKE 'VT-9%';
INSERT INTO installation (id, customer_id, street, postal_code, city, serial_number, scheduled_at, status, version)
SELECT UUID_v4(),
       UUID_v4(),
       CONCAT(seq MOD 200 + 1, ' rue des Lilas'),
       LPAD(seq MOD 95 * 1000 + 1000, 5, '0'),
       'Paris',
       CONCAT('VT-9', LPAD(seq, 7, '0')),
       TIMESTAMPADD(MINUTE, -seq, '2026-12-01 09:00:00'),
       'COMPLETED',
       0
FROM seq_1_to_2000000;
