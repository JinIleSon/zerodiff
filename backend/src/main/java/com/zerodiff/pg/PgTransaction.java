package com.zerodiff.pg;

import java.time.OffsetDateTime;

/** PG 거래 원장의 한 줄(승인 또는 취소 1건). 대사 시 PG 쪽 결제 목록을 찾는 데 쓴다. */
public record PgTransaction(
        String transactionKey,
        String paymentKey,
        String orderId,
        String status,
        long amount,
        OffsetDateTime transactionAt
) {
}
