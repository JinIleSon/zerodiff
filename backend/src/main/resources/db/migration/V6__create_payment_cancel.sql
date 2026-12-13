-- 취소(환불) 요청 1건 = 1행. 부분 취소가 여러 번 일어날 수 있다.
CREATE TABLE payment_cancel (
    id                  BIGSERIAL PRIMARY KEY,
    payment_id          BIGINT       NOT NULL REFERENCES payment (id),
    order_number        VARCHAR(64)  NOT NULL,
    amount              BIGINT       NOT NULL CHECK (amount > 0),
    reason              VARCHAR(200) NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    pg_idempotency_key  VARCHAR(100) NOT NULL UNIQUE,
    failure_message     VARCHAR(500),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_payment_cancel_payment ON payment_cancel (payment_id);
CREATE INDEX idx_payment_cancel_status ON payment_cancel (status);
