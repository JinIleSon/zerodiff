-- 클라이언트가 보낸 Idempotency-Key별 처리 결과. 같은 키의 재요청에는 저장된 응답을 그대로 돌려준다.
CREATE TABLE idempotency_record (
    scope            VARCHAR(50)  NOT NULL,
    idempotency_key  VARCHAR(100) NOT NULL,
    request_hash     VARCHAR(64)  NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    response_status  INT,
    response_body    TEXT,
    locked_until     TIMESTAMPTZ  NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at     TIMESTAMPTZ,
    PRIMARY KEY (scope, idempotency_key)
);
CREATE INDEX idx_idempotency_created ON idempotency_record (created_at);
