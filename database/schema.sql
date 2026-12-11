BEGIN;

CREATE TABLE customers (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    CONSTRAINT customers_name_not_blank CHECK (btrim(name) <> '')
);

CREATE TABLE recipients (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES customers (id),
    name VARCHAR(150) NOT NULL,
    CONSTRAINT recipients_name_not_blank CHECK (btrim(name) <> ''),
    CONSTRAINT recipients_id_customer_unique UNIQUE (id, customer_id)
);

CREATE TABLE transfers (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES customers (id),
    recipient_id BIGINT NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    fee NUMERIC(12, 2) NOT NULL,
    total NUMERIC(12, 2) NOT NULL,
    status VARCHAR(9) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT transfers_recipient_customer_fk
        FOREIGN KEY (recipient_id, customer_id)
        REFERENCES recipients (id, customer_id),
    CONSTRAINT transfers_amount_range CHECK (amount BETWEEN 10.00 AND 1000.00),
    CONSTRAINT transfers_fee_correct
        CHECK (fee = GREATEST(2.00, ROUND(amount * 0.03, 2))),
    CONSTRAINT transfers_total_correct CHECK (total = amount + fee),
    CONSTRAINT transfers_status_valid
        CHECK (status IN ('PENDING', 'PAID', 'FAILED', 'CANCELLED'))
);

CREATE INDEX recipients_customer_idx ON recipients (customer_id);
CREATE INDEX transfers_customer_created_idx ON transfers (customer_id, created_at DESC);
CREATE INDEX transfers_recipient_customer_idx ON transfers (recipient_id, customer_id);
CREATE INDEX transfers_pending_created_idx ON transfers (created_at)
    WHERE status = 'PENDING';

COMMIT;
