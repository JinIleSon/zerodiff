package com.zerodiff.pg;

import java.time.OffsetDateTime;

/**
 * PG가 알려준 결제의 현재 상태. 우리 DB가 아니라 PG를 기준으로 한 "사실"이다.
 *
 * @param status READY, IN_PROGRESS, WAITING_FOR_DEPOSIT, DONE, CANCELED, PARTIAL_CANCELED, ABORTED, EXPIRED
 */
public record PgPayment(
        String paymentKey,
        String orderId,
        String status,
        long totalAmount,
        long balanceAmount,
        String method,
        OffsetDateTime approvedAt
) {

    public boolean isDone() {
        return "DONE".equals(status);
    }

    public boolean isCanceled() {
        return "CANCELED".equals(status);
    }

    public boolean isPartialCanceled() {
        return "PARTIAL_CANCELED".equals(status);
    }

    /** 인증까지만 끝났고 승인은 아직인 상태. 같은 멱등키로 승인을 다시 요청해도 안전하다. */
    public boolean isAwaitingConfirm() {
        return "IN_PROGRESS".equals(status);
    }

    /** 더 이상 승인될 수 없는 상태 */
    public boolean isTerminallyFailed() {
        return "ABORTED".equals(status) || "EXPIRED".equals(status);
    }
}
