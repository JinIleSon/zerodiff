package com.zerodiff.payment;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentQueryService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventRepository eventRepository;
    private final PaymentCancelRepository cancelRepository;

    public record EventView(PaymentEventType type, PaymentEventSource source, String detail, Instant createdAt) {
    }

    public record CancelView(long amount, String reason, CancelStatus status, String failureMessage, Instant createdAt) {
    }

    public record PaymentDetail(PaymentResponse payment, List<EventView> events, List<CancelView> cancels) {
    }

    @Transactional(readOnly = true)
    public PaymentDetail detail(String orderNumber) {
        Payment payment = paymentRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.PAYMENT_NOT_FOUND));
        List<EventView> events = eventRepository.findByPaymentIdOrderByIdAsc(payment.getId()).stream()
                .map(e -> new EventView(e.getType(), e.getSource(), e.getDetail(), e.getCreatedAt()))
                .toList();
        List<CancelView> cancels = cancelRepository.findByPaymentIdOrderByIdAsc(payment.getId()).stream()
                .map(c -> new CancelView(c.getAmount(), c.getReason(), c.getStatus(), c.getFailureMessage(), c.getCreatedAt()))
                .toList();
        return new PaymentDetail(PaymentResponse.from(payment), events, cancels);
    }
}
