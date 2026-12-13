-- 토스 결제창 없이 체험하는 "모의 PG" 원장. 운영에서는 토스와 나란히 쓰이고 paymentKey가 sim_ 으로 시작한다.
-- 서버가 재시작돼도 대사가 어긋나지 않도록 메모리가 아니라 DB에 둔다.
create table sim_pg_payment (
    payment_key    varchar(64) primary key,
    order_id       varchar(64)  not null,
    status         varchar(30)  not null,
    total_amount   bigint       not null,
    balance_amount bigint       not null,
    approved_at    timestamptz,
    created_at     timestamptz  not null default now()
);

create index idx_sim_pg_payment_order on sim_pg_payment (order_id);

create table sim_pg_transaction (
    id             bigserial primary key,
    payment_key    varchar(64)  not null,
    order_id       varchar(64)  not null,
    status         varchar(30)  not null,
    amount         bigint       not null,
    transaction_at timestamptz  not null default now()
);

create index idx_sim_pg_transaction_at on sim_pg_transaction (transaction_at);

-- 같은 멱등키로 다시 요청하면 처음 결과(성공 또는 거절)를 그대로 돌려준다.
create table sim_pg_idempotency (
    idempotency_key varchar(200) primary key,
    payment_key     varchar(64)  not null,
    error_code      varchar(60),
    error_message   varchar(300),
    created_at      timestamptz  not null default now()
);
