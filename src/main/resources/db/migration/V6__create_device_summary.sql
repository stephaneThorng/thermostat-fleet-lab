-- Read model of US6: a customer's devices, fed by the Fleet events and read by GET /customers/{id}/devices. The
-- events can arrive in any order, so a line may start with a status or a setpoint change and get its customer from
-- the activation later: every column but the key stays empty until an event brings it. Each field keeps the time of
-- the change it holds, and only a more recent change replaces it.
CREATE TABLE device_summary (
    device_id           UUID         NOT NULL PRIMARY KEY,
    customer_id         UUID         NULL,
    serial_number       CHAR(11)     NULL,
    status              VARCHAR(16)  NULL,
    status_changed_at   DATETIME(6)  NULL,
    setpoint            DECIMAL(3,1) NULL,
    setpoint_changed_at DATETIME(6)  NULL,
    INDEX idx_device_summary_customer_id (customer_id)
);

-- The devices activated before this view existed: built once from the device table. The oldest possible times let
-- any event still in flight win.
INSERT INTO device_summary
    (device_id, customer_id, serial_number, status, status_changed_at, setpoint, setpoint_changed_at)
SELECT id, customer_id, serial_number, status, '1970-01-01 00:00:01', setpoint, '1970-01-01 00:00:01'
FROM device;
