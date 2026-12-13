CREATE TABLE product (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500) NOT NULL,
    category    VARCHAR(30)  NOT NULL,
    price       BIGINT       NOT NULL CHECK (price > 0),
    color_hex   VARCHAR(7)   NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 사용자에게 보이는 주문번호(order_number)는 PG에 orderId로 전달된다.
CREATE TABLE orders (
    id            BIGSERIAL PRIMARY KEY,
    order_number  VARCHAR(64)  NOT NULL UNIQUE,
    customer_key  VARCHAR(64)  NOT NULL,
    order_name    VARCHAR(100) NOT NULL,
    total_amount  BIGINT       NOT NULL CHECK (total_amount > 0),
    status        VARCHAR(30)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_orders_customer ON orders (customer_key, created_at DESC);

-- 결제 시점 가격을 스냅샷으로 저장한다. 상품 가격이 바뀌어도 주문 금액은 변하지 않는다.
CREATE TABLE order_item (
    id           BIGSERIAL PRIMARY KEY,
    order_id     BIGINT       NOT NULL REFERENCES orders (id),
    product_id   BIGINT       NOT NULL REFERENCES product (id),
    product_name VARCHAR(100) NOT NULL,
    unit_price   BIGINT       NOT NULL,
    quantity     INT          NOT NULL CHECK (quantity > 0)
);
CREATE INDEX idx_order_item_order ON order_item (order_id);
