package com.zerodiff.payment;

import com.zerodiff.pg.PgPayment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * PG를 기준(source of truth)으로 우리 결제 상태를 맞춘다.
 * 복구 스케줄러, 웹훅, 대사 결과 조치가 모두 이 한 곳을 거친다.
 * 짧은 트랜잭션 안에서 행 잠금(SELECT ... FOR UPDATE)을 잡고 판단·반영하므로,
 * 웹훅과 스케줄러가 같은 결제를 동시에 맞추더라도 결과가 섞이지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentSyncService {

    private final PaymentRepository paymentRepository;
    private final PaymentHistory history;
    private final OrderStatusSynchronizer orderStatusSynchronizer;
    private final PaymentCancelRepository cancelRepository;

    @Transactional
    public Payment sync(Long paymentId, PgPayment pg, PaymentEventSource source) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();

        if (!payment.getOrderNumber().equals(pg.orderId())) {
            throw new IllegalArgumentException("다른 주문의 PG 결제입니다: " + pg.orderId());
        }
        if (pg.totalAmount() != payment.getAmount()) {
            // 금액이 다른 결제를 자동으로 '완료' 처리하지 않는다. 사람이 확인해야 한다.
            payment.flagManualReview();
            history.record(payment, PaymentEventType.MANUAL_REVIEW_REQUIRED, source,
                    "PG 금액(" + pg.totalAmount() + ")과 주문 금액(" + payment.getAmount() + ")이 다름");
            return payment;
        }

        if (payment.getStatus().isPaid() && pg.balanceAmount() != payment.getBalanceAmount()
                && cancelRepository.existsByPaymentIdAndStatusIn(paymentId, List.of(CancelStatus.REQUESTED, CancelStatus.UNKNOWN))) {
            // 처리 중인 취소가 있으면 잔액은 취소 흐름이 맞춘다. 여기서 덮어쓰면 예약분이 사라진다.
            return payment;
        }

        PaymentStatus before = payment.getStatus();
        long balanceBefore = payment.getBalanceAmount();
        payment.applyPgState(pg);
        if (before == payment.getStatus() && balanceBefore == payment.getBalanceAmount()) {
            return payment;
        }

        orderStatusSynchronizer.sync(payment);
        PaymentEventType type = switch (payment.getStatus()) {
            case DONE -> before == PaymentStatus.UNKNOWN || before == PaymentStatus.IN_PROGRESS
                    ? PaymentEventType.RECOVERED_AS_DONE : PaymentEventType.SYNCED_FROM_PG;
            case ABORTED -> PaymentEventType.RECOVERED_AS_ABORTED;
            default -> PaymentEventType.SYNCED_FROM_PG;
        };
        history.record(payment, type, source,
                before + " → " + payment.getStatus() + " (PG status=" + pg.status() + ", balance=" + pg.balanceAmount() + ")");
        log.info("PG 기준 동기화 orderNumber={} {} -> {}", payment.getOrderNumber(), before, payment.getStatus());
        return payment;
    }

    @Transactional
    public void abort(Long paymentId, String code, String message, PaymentEventSource source) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        if (payment.getStatus().isFinal()) {
            return;
        }
        payment.abort(code, message);
        orderStatusSynchronizer.sync(payment);
        history.record(payment, PaymentEventType.RECOVERED_AS_ABORTED, source, code + ": " + message);
    }

    @Transactional
    public void reschedule(Long paymentId, Instant next, String note, PaymentEventSource source) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        if (payment.getStatus().isFinal()) {
            return;
        }
        payment.scheduleNextCheck(next);
        history.record(payment, PaymentEventType.RECOVERY_CHECKED, source,
                note + " / 다음 확인 " + next);
    }

    @Transactional
    public void flagManualReview(Long paymentId, String reason, PaymentEventSource source) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        payment.flagManualReview();
        history.record(payment, PaymentEventType.MANUAL_REVIEW_REQUIRED, source, reason);
    }
}
