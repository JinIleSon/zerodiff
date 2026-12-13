package com.zerodiff.payment;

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
public class PaymentEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long paymentId;
    private String orderNumber;

    @Enumerated(EnumType.STRING)
    private PaymentEventType type;

    @Enumerated(EnumType.STRING)
    private PaymentEventSource source;

    private String detail;
    private Instant createdAt;

    public static PaymentEvent of(Payment payment, PaymentEventType type, PaymentEventSource source, String detail) {
        PaymentEvent e = new PaymentEvent();
        e.paymentId = payment.getId();
        e.orderNumber = payment.getOrderNumber();
        e.type = type;
        e.source = source;
        e.detail = detail == null || detail.length() <= 1000 ? detail : detail.substring(0, 1000);
        e.createdAt = Instant.now();
        return e;
    }
}
