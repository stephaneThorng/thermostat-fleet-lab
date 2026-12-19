-- Contexte Installation : l'agrégat Installation (ADR-0002) et l'outbox partagée, écrits dans la même transaction.
CREATE TABLE installation (
    id            UUID         NOT NULL PRIMARY KEY,
    customer_id   UUID         NOT NULL,
    street        VARCHAR(255) NOT NULL,
    postal_code   CHAR(5)      NOT NULL,
    city          VARCHAR(255) NOT NULL,
    serial_number CHAR(11)     NOT NULL,
    scheduled_at  DATETIME(6)  NOT NULL,
    status        VARCHAR(16)  NOT NULL,
    version       BIGINT       NOT NULL
);

-- Un message par événement, en attente tant que published_at est vide ; le relais (US2) les publie vers RabbitMQ.
CREATE TABLE outbox_message (
    id             UUID         NOT NULL PRIMARY KEY,
    aggregate_type VARCHAR(64)  NOT NULL,
    aggregate_id   UUID         NOT NULL,
    event_type     VARCHAR(128) NOT NULL,
    payload        JSON         NOT NULL,
    occurred_at    DATETIME(6)  NOT NULL,
    published_at   DATETIME(6)  NULL,
    INDEX idx_outbox_message_pending (published_at, occurred_at)
);
