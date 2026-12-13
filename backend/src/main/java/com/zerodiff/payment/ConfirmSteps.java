package com.zerodiff.payment;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.order.Order;
import com.zerodiff.pg.PgPayment;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * 결제 승인 흐름을 짧은 트랜잭션 여러 개로 나눈 단계들.
 * PG 호출(최대 수십 초)이 DB 트랜잭션 밖에서 일어나도록, 호출 전후를 각각 별도 트랜잭션으로 둔다.
 * PG 응답을 기다리는 동안 DB 커넥션과 행 잠금을 붙잡고 있지 않기 위함이다.
 */
@Component
@RequiredArgsConstructor
public class ConfirmSteps {

    static final Duration FIRST_RECOVERY_DELAY = Duration.ofSeconds(10);

    private final PaymentRepository paymentRepository;
    private final PaymentHistory history;
    private final OrderStatusSynchronizer orderStatusSynchronizer;

    /** 1단계: READY → IN_PROGRESS. 이 전이에 성공한 요청 하나만 PG를 호출할 수 있다. */
    @Transactional
    public Payment begin(Order order, String paymentKey) {
        paymentRepository.insertReadyIfAbsent(order.getId(), order.getOrderNumber(), order.getTotalAmount());
        Payment payment = paymentRepository.findByOrderNumber(order.getOrderNumber()).orElseThrow();

        int updated = paymentRepository.startConfirm(payment.getId(), paymentKey,
                PaymentStatus.READY, PaymentStatus.IN_PROGRESS, Instant.now());
        if (updated == 0) {
            return null;
        }
        Payment started = paymentRepository.findById(payment.getId()).orElseThrow();
        history.record(started, PaymentEventType.CONFIRM_REQUESTED, PaymentEventSource.API, "paymentKey=" + paymentKey);
        return started;
    }

    /** 이미 다른 요청이 승인을 시작했거나 끝낸 결제에 대한 처리. */
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = ApiException.class)
    public Payment rejectDuplicate(String orderNumber, String paymentKey) {
        Payment current = paymentRepository.findByOrderNumber(orderNumber).orElseThrow();
        history.record(current, PaymentEventType.DUPLICATE_CONFIRM_BLOCKED, PaymentEventSource.API,
                "PG 호출 없이 차단, 현재 상태=" + current.getStatus());
        if (current.getStatus().isPaid() && paymentKey.equals(current.getPaymentKey())) {
            // 같은 결제를 다시 승인하려는 요청이면 이미 끝난 결과를 돌려준다.
            return current;
        }
        throw switch (current.getStatus()) {
            case IN_PROGRESS, UNKNOWN -> new ApiException(ErrorCode.PAYMENT_IN_PROGRESS);
            default -> new ApiException(ErrorCode.INVALID_PAYMENT_STATE,
                    "현재 결제 상태(" + current.getStatus() + ")에서는 승인할 수 없습니다.");
        };
    }

    /** 3-a단계: PG 승인 성공. */
    @Transactional
    public Payment succeed(Long paymentId, PgPayment pg) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        if (payment.getStatus() != PaymentStatus.IN_PROGRESS) {
            // 그 사이 복구 스케줄러나 웹훅이 먼저 확정했다. 이미 PG 기준으로 맞춰져 있으므로 아무것도 하지 않는다.
            return payment;
        }
        payment.applyPgState(pg);
        orderStatusSynchronizer.sync(payment);
        history.record(payment, PaymentEventType.CONFIRM_SUCCEEDED, PaymentEventSource.API,
                "method=" + pg.method() + ", amount=" + pg.totalAmount());
        return payment;
    }

    /** 3-b단계: PG가 명확히 거절. */
    @Transactional
    public Payment reject(Long paymentId, String code, String message) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        if (payment.getStatus() != PaymentStatus.IN_PROGRESS) {
            return payment;
        }
        payment.abort(code, message);
        orderStatusSynchronizer.sync(payment);
        history.record(payment, PaymentEventType.CONFIRM_REJECTED, PaymentEventSource.API, code + ": " + message);
        return payment;
    }

    /** 3-c단계: 결과 불명. 실패로 확정하지 않고 복구 대상으로 넘긴다. */
    @Transactional
    public Payment markUnknown(Long paymentId, String reason) {
        Instant now = Instant.now();
        paymentRepository.transition(paymentId, PaymentStatus.IN_PROGRESS, PaymentStatus.UNKNOWN,
                now.plus(FIRST_RECOVERY_DELAY), now);
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        history.record(payment, PaymentEventType.CONFIRM_RESULT_UNKNOWN, PaymentEventSource.API, reason);
        return payment;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordTampering(Order order, long requestedAmount) {
        paymentRepository.insertReadyIfAbsent(order.getId(), order.getOrderNumber(), order.getTotalAmount());
        Payment payment = paymentRepository.findByOrderNumber(order.getOrderNumber()).orElseThrow();
        history.record(payment, PaymentEventType.AMOUNT_TAMPERING_BLOCKED, PaymentEventSource.API,
                "요청 금액=" + requestedAmount + ", 주문 금액=" + order.getTotalAmount());
    }
}
