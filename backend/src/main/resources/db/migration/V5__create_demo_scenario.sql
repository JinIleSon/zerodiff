-- 포트폴리오 시연용 장애 주입 설정. 주문 단위로 한 번만 적용된다.
CREATE TABLE demo_scenario (
    order_number VARCHAR(64) PRIMARY KEY,
    scenario     VARCHAR(40) NOT NULL,
    consumed     BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
