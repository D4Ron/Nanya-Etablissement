-- Writes sent again by a device that was offline (or that lost the answer) are applied once:
-- the first answer is kept for seven days under the key the device chose.
CREATE TABLE idempotent_requests (
    id           uuid PRIMARY KEY,
    account_id   uuid         NOT NULL,
    idem_key     varchar(80)  NOT NULL,
    method       varchar(10)  NOT NULL,
    path         varchar(300) NOT NULL,
    status       int          NOT NULL,
    content_type varchar(120),
    body         text,
    created_at   timestamp with time zone NOT NULL,
    CONSTRAINT uq_idempotent_requests UNIQUE (account_id, idem_key)
);
CREATE INDEX ix_idempotent_requests_created ON idempotent_requests (created_at);
