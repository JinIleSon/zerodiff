package com.zerodiff.payment;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.pg.PgPayment;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 취소 흐름의 트랜잭션 단계. 승인과 마찬가지로 PG 호출은 트랜잭션 밖에서 한다. */
@Component
@RequiredArgsConstructor
public class CancelSteps {

    private final PaymentRepository paymentRepository;
    private final PaymentCancelRepository cancelRepository;
    private final PaymentHistory history;
    private final OrderStatusSynchronizer orderStatusSynchronizer;

    @Transactional
    public PaymentCancel begin(String orderNumber, Long requestedAmount, String reason) {
        Payment payment = paymentRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.PAYMENT_NOT_FOUND));
        if (!payment.getStatus().isPaid()) {
            throw new ApiException(ErrorCode.INVALID_PAYMENT_STATE,
                    "현재 결제 상태(" + payment.getStatus() + ")에서는 취소할 수 없습니다.");
        }
        long amount = requestedAmount == null ? payment.getBalanceAmount() : requestedAmount;
        if (amount <= 0 || paymentRepository.reserveCancel(payment.getId(), amount) == 0) {
            throw new ApiException(ErrorCode.CANCEL_AMOUNT_EXCEEDED,
                    "취소 가능 금액은 " + payment.getBalanceAmount() + "원입니다.");
        }
        PaymentCancel cancel = cancelRepository.save(PaymentCancel.request(payment, amount, reason));
        history.record(payment, PaymentEventType.CANCEL_REQUESTED, PaymentEventSource.API,
                "amount=" + amount + ", reason=" + reason);
        return cancel;
    }

    @Transactional
    public Payment succeed(Long cancelId, PgPayment pg, PaymentEventSource source) {
        PaymentCancel cancel = cancelRepository.findById(cancelId).orElseThrow();
        Payment payment = paymentRepository.findByIdForUpdate(cancel.getPaymentId()).orElseThrow();
        if (cancel.getStatus() == CancelStatus.DONE) {
            return payment;
        }
        cancel.done();
        payment.applyCancelResult();
        orderStatusSynchronizer.sync(payment);
        history.record(payment, PaymentEventType.CANCEL_SUCCEEDED, source,
                "amount=" + cancel.getAmount() + ", 내부 잔액=" + payment.getBalanceAmount() + ", PG 잔액=" + pg.balanceAmount());
        return payment;
    }

    @Transactional
    public void fail(Long cancelId, String code, String message, PaymentEventSource source) {
        PaymentCancel cancel = cancelRepository.findById(cancelId).orElseThrow();
        if (cancel.getStatus() == CancelStatus.DONE || cancel.getStatus() == CancelStatus.FAILED) {
            return;
        }
        Payment payment = paymentRepository.findByIdForUpdate(cancel.getPaymentId()).orElseThrow();
        cancel.fail(code + ": " + message);
        paymentRepository.releaseCancel(payment.getId(), cancel.getAmount());
        history.record(payment, PaymentEventType.CANCEL_REJECTED, source, code + ": " + message);
    }

    @Transactional
    public void unknown(Long cancelId, String message) {
        PaymentCancel cancel = cancelRepository.findById(cancelId).orElseThrow();
        cancel.unknown(message);
        Payment payment = paymentRepository.findById(cancel.getPaymentId()).orElseThrow();
        history.record(payment, PaymentEventType.CANCEL_RESULT_UNKNOWN, PaymentEventSource.API, message);
    }
}
