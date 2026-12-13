package com.zerodiff.payment;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 결제 이벤트 로그 기록기. 호출한 쪽의 트랜잭션에 함께 묶인다. */
@Component
@RequiredArgsConstructor
public class PaymentHistory {

    private final PaymentEventRepository eventRepository;

    public void record(Payment payment, PaymentEventType type, PaymentEventSource source, String detail) {
        eventRepository.save(PaymentEvent.of(payment, type, source, detail));
    }
}
