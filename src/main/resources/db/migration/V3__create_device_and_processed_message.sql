-- Fleet context: the Device aggregate. installation_id is a reference to the other context, not a foreign key, so
-- that the contexts stay separable (ADR-0001). Both unique keys are business rules guarded by the database.
CREATE TABLE device (
    id              UUID         NOT NULL PRIMARY KEY,
    serial_number   CHAR(11)     NOT NULL,
    customer_id     UUID         NOT NULL,
    installation_id UUID         NOT NULL,
    status          VARCHAR(16)  NOT NULL,
    setpoint        DECIMAL(3,1) NOT NULL,
    version         BIGINT       NOT NULL,
    CONSTRAINT uk_device_serial_number UNIQUE (serial_number),
    CONSTRAINT uk_device_installation_id UNIQUE (installation_id)
);

-- Messages already handled by the Fleet listener, by messageId: a message delivered twice is applied once.
CREATE TABLE processed_message (
    message_id   UUID        NOT NULL PRIMARY KEY,
    processed_at DATETIME(6) NOT NULL
);
