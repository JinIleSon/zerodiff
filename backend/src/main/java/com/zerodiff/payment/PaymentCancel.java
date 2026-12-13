package com.zerodiff.payment;

import com.zerodiff.common.BaseTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentCancel extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long paymentId;
    private String orderNumber;
    private long amount;
    private String reason;

    @Enumerated(EnumType.STRING)
    private CancelStatus status;

    /** PG 취소 API에 보내는 멱등키. 결과 불명일 때 같은 키로 재요청해 이중 환불을 막는다. */
    private String pgIdempotencyKey;
    private String failureMessage;

    public static PaymentCancel request(Payment payment, long amount, String reason) {
        PaymentCancel c = new PaymentCancel();
        c.paymentId = payment.getId();
        c.orderNumber = payment.getOrderNumber();
        c.amount = amount;
        c.reason = reason;
        c.status = CancelStatus.REQUESTED;
        c.pgIdempotencyKey = "cancel-" + UUID.randomUUID();
        return c;
    }

    void done() {
        this.status = CancelStatus.DONE;
    }

    void fail(String message) {
        this.status = CancelStatus.FAILED;
        this.failureMessage = message;
    }

    void unknown(String message) {
        this.status = CancelStatus.UNKNOWN;
        this.failureMessage = message;
    }
}
