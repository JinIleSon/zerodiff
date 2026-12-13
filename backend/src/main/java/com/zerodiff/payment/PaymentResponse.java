package com.zerodiff.payment;

import java.time.Instant;

public record PaymentResponse(
        String orderNumber,
        String paymentKey,
        PaymentStatus status,
        long amount,
        long balanceAmount,
        String method,
        Instant approvedAt,
        String failureCode,
        String failureMessage,
        boolean manualReview,
        int checkCount,
        Instant nextCheckAt,
        Instant updatedAt
) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getOrderNumber(), p.getPaymentKey(), p.getStatus(), p.getAmount(),
                p.getBalanceAmount(), p.getMethod(), p.getApprovedAt(), p.getFailureCode(), p.getFailureMessage(),
                p.isManualReview(), p.getCheckCount(), p.getNextCheckAt(), p.getUpdatedAt());
    }
}
