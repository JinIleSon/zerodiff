package com.zerodiff.reconciliation;

import com.zerodiff.payment.Payment;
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
public class ReconciliationItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long runId;
    private String orderNumber;
    private String paymentKey;

    @Enumerated(EnumType.STRING)
    private MismatchType mismatchType;

    private String internalStatus;
    private String pgStatus;
    private Long internalAmount;
    private Long pgAmount;
    private Long internalBalance;
    private Long pgBalance;
    private boolean resolved;
    private String resolution;
    private Instant resolvedAt;

    public static ReconciliationItem of(Long runId, String paymentKey, MismatchType type, Payment internal, PgPayment pg) {
        ReconciliationItem item = new ReconciliationItem();
        item.runId = runId;
        item.paymentKey = paymentKey;
        item.mismatchType = type;
        if (internal != null) {
            item.orderNumber = internal.getOrderNumber();
            item.internalStatus = internal.getStatus().name();
            item.internalAmount = internal.getAmount();
            item.internalBalance = internal.getBalanceAmount();
        }
        if (pg != null) {
            item.orderNumber = item.orderNumber == null ? pg.orderId() : item.orderNumber;
            item.pgStatus = pg.status();
            item.pgAmount = pg.totalAmount();
            item.pgBalance = pg.balanceAmount();
        }
        return item;
    }

    void resolve(String resolution) {
        this.resolved = true;
        this.resolution = resolution;
        this.resolvedAt = Instant.now();
    }
}
