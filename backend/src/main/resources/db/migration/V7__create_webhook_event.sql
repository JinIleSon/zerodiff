-- 받은 웹훅 원문을 먼저 저장하고 처리한다. 같은 본문이 재전송되면 dedup_key로 걸러낸다.
CREATE TABLE webhook_event (
    id            BIGSERIAL PRIMARY KEY,
    dedup_key     VARCHAR(64)  NOT NULL UNIQUE,
    event_type    VARCHAR(50),
    order_id      VARCHAR(64),
    payment_key   VARCHAR(200),
    payload       TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    attempts      INT          NOT NULL DEFAULT 0,
    last_error    VARCHAR(500),
    received_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    processed_at  TIMESTAMPTZ
);
CREATE INDEX idx_webhook_event_status ON webhook_event (status);
