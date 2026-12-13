package com.zerodiff.order;

public enum OrderStatus {
    /** 주문 생성, 결제 전 */
    CREATED,
    /** 결제 완료 */
    PAID,
    /** 결제 실패(승인 거절, 인증 만료 등) */
    PAYMENT_FAILED,
    /** 일부 금액 환불 */
    PARTIALLY_REFUNDED,
    /** 전액 환불 */
    REFUNDED
}
