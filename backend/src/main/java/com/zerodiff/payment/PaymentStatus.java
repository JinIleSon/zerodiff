package com.zerodiff.payment;

public enum PaymentStatus {
    /** 승인 요청 전 */
    READY,
    /** 우리 서버가 PG에 승인 요청을 보내는 중 */
    IN_PROGRESS,
    /** 승인 완료 */
    DONE,
    /** PG 응답을 받지 못해 승인 여부를 모름. 복구 스케줄러가 PG 조회로 확정한다. */
    UNKNOWN,
    /** 승인 실패로 확정 */
    ABORTED,
    PARTIAL_CANCELED,
    CANCELED;

    public boolean isPaid() {
        return this == DONE || this == PARTIAL_CANCELED;
    }

    public boolean isFinal() {
        return this == DONE || this == ABORTED || this == PARTIAL_CANCELED || this == CANCELED;
    }
}
