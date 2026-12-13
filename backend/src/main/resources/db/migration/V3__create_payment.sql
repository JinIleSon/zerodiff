CREATE TABLE payment (
    id              BIGSERIAL PRIMARY KEY,
    order_id        BIGINT       NOT NULL UNIQUE REFERENCES orders (id),
    order_number    VARCHAR(64)  NOT NULL UNIQUE,
    payment_key     VARCHAR(200) UNIQUE,
    amount          BIGINT       NOT NULL,
    balance_amount  BIGINT       NOT NULL,
    status          VARCHAR(30)  NOT NULL,
    method          VARCHAR(50),
    approved_at     TIMESTAMPTZ,
    failure_code    VARCHAR(100),
    failure_message VARCHAR(500),
    -- 결과 불명 결제 복구 스케줄링
    check_count     INT          NOT NULL DEFAULT 0,
    next_check_at   TIMESTAMPTZ,
    manual_review   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_payment_recovery ON payment (status, next_check_at);
CREATE INDEX idx_payment_created ON payment (created_at);

-- 결제에 일어난 모든 일을 지우지 않고 쌓는 이벤트 로그. 장애 분석과 대사 근거가 된다.
CREATE TABLE payment_event (
    id           BIGSERIAL PRIMARY KEY,
    payment_id   BIGINT       NOT NULL REFERENCES payment (id),
    order_number VARCHAR(64)  NOT NULL,
    type         VARCHAR(50)  NOT NULL,
    source       VARCHAR(30)  NOT NULL,
    detail       VARCHAR(1000),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_payment_event_payment ON payment_event (payment_id, id);
