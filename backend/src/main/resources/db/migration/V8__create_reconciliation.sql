-- 하루치 PG 거래와 우리 결제를 맞춰본 기록
CREATE TABLE reconciliation_run (
    id              BIGSERIAL PRIMARY KEY,
    target_date     DATE         NOT NULL,
    trigger         VARCHAR(20)  NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    pg_count        INT          NOT NULL DEFAULT 0,
    internal_count  INT          NOT NULL DEFAULT 0,
    matched_count   INT          NOT NULL DEFAULT 0,
    mismatch_count  INT          NOT NULL DEFAULT 0,
    skipped_count   INT          NOT NULL DEFAULT 0,
    error           VARCHAR(500),
    started_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    finished_at     TIMESTAMPTZ
);

CREATE TABLE reconciliation_item (
    id                BIGSERIAL PRIMARY KEY,
    run_id            BIGINT       NOT NULL REFERENCES reconciliation_run (id),
    order_number      VARCHAR(64),
    payment_key       VARCHAR(200) NOT NULL,
    mismatch_type     VARCHAR(30)  NOT NULL,
    internal_status   VARCHAR(30),
    pg_status         VARCHAR(30),
    internal_amount   BIGINT,
    pg_amount         BIGINT,
    internal_balance  BIGINT,
    pg_balance        BIGINT,
    resolved          BOOLEAN      NOT NULL DEFAULT false,
    resolution        VARCHAR(300),
    resolved_at       TIMESTAMPTZ
);
CREATE INDEX idx_recon_item_run ON reconciliation_item (run_id);
CREATE INDEX idx_recon_item_unresolved ON reconciliation_item (resolved) WHERE resolved = false;
