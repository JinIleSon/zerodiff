package com.zerodiff.payment;

import com.zerodiff.common.BaseTimeEntity;
import com.zerodiff.pg.PgPayment;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orderId;
    private String orderNumber;
    private String paymentKey;
    private long amount;
    private long balanceAmount;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    private String method;
    private Instant approvedAt;
    private String failureCode;
    private String failureMessage;
    private int checkCount;
    private Instant nextCheckAt;
    private boolean manualReview;

    /** PG 기준 상태로 맞춘다. 반드시 행 잠금(PESSIMISTIC_WRITE)을 잡은 상태에서 호출한다. */
    void applyPgState(PgPayment pg) {
        if (this.paymentKey == null) {
            this.paymentKey = pg.paymentKey();
        }
        this.method = pg.method();
        if (pg.approvedAt() != null) {
            this.approvedAt = pg.approvedAt().toInstant();
        }
        this.balanceAmount = pg.balanceAmount();
        if (pg.isDone()) {
            this.status = PaymentStatus.DONE;
        } else if (pg.isPartialCanceled()) {
            this.status = PaymentStatus.PARTIAL_CANCELED;
        } else if (pg.isCanceled()) {
            this.status = PaymentStatus.CANCELED;
        } else if (pg.isTerminallyFailed()) {
            this.status = PaymentStatus.ABORTED;
            this.failureCode = "PG_" + pg.status();
        }
        this.nextCheckAt = null;
        this.manualReview = false;
    }

    void abort(String code, String message) {
        this.status = PaymentStatus.ABORTED;
        this.failureCode = code;
        this.failureMessage = truncate(message);
        this.nextCheckAt = null;
    }

    void scheduleNextCheck(Instant next) {
        this.nextCheckAt = next;
    }

    void flagManualReview() {
        this.manualReview = true;
        this.nextCheckAt = null;
    }

    private static String truncate(String s) {
        return s == null || s.length() <= 500 ? s : s.substring(0, 500);
    }
}
