package com.zerodiff.payment;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.pg.PgClient;
import com.zerodiff.pg.PgPayment;
import com.zerodiff.pg.PgRejectedException;
import com.zerodiff.pg.PgUnknownResultException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 결제 취소(부분 환불 포함).
 * <pre>
 *  [tx] 잔액 예약(조건부 차감) + 취소 요청 기록 → PG 취소(트랜잭션 밖) → [tx] 완료 | 실패(예약 해제) | 결과 불명
 * </pre>
 * 결과 불명 취소는 같은 PG 멱등키로 재요청한다. PG가 이미 처리했다면 처음 결과가 그대로 오므로 이중 환불이 없다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentCancelService {

    private final CancelSteps steps;
    private final PaymentRepository paymentRepository;
    private final PaymentCancelRepository cancelRepository;
    private final PgClient pgClient;

    public Payment cancel(String orderNumber, Long amount, String reason) {
        PaymentCancel cancel = steps.begin(orderNumber, amount, reason);
        String paymentKey = paymentRepository.findById(cancel.getPaymentId()).orElseThrow().getPaymentKey();
        try {
            PgPayment pg = pgClient.cancel(paymentKey, reason, cancel.getAmount(), cancel.getPgIdempotencyKey());
            return steps.succeed(cancel.getId(), pg, PaymentEventSource.API);
        } catch (PgRejectedException e) {
            steps.fail(cancel.getId(), e.code(), e.getMessage(), PaymentEventSource.API);
            throw new ApiException(ErrorCode.PG_REJECTED, e.getMessage() + " (" + e.code() + ")");
        } catch (PgUnknownResultException e) {
            log.warn("결제 취소 결과 불명 orderNumber={} reason={}", orderNumber, e.getMessage());
            steps.unknown(cancel.getId(), e.getMessage());
            return paymentRepository.findById(cancel.getPaymentId()).orElseThrow();
        }
    }

    @Scheduled(fixedDelayString = "${zerodiff.recovery.interval:10s}", initialDelayString = "${zerodiff.recovery.initial-delay:15s}")
    public void retryUnknownCancels() {
        for (PaymentCancel cancel : cancelRepository.findTop20ByStatusOrderByIdAsc(CancelStatus.UNKNOWN)) {
            String paymentKey = paymentRepository.findById(cancel.getPaymentId()).orElseThrow().getPaymentKey();
            try {
                PgPayment pg = pgClient.cancel(paymentKey, cancel.getReason(), cancel.getAmount(),
                        cancel.getPgIdempotencyKey());
                steps.succeed(cancel.getId(), pg, PaymentEventSource.RECOVERY);
            } catch (PgRejectedException e) {
                steps.fail(cancel.getId(), e.code(), e.getMessage(), PaymentEventSource.RECOVERY);
            } catch (PgUnknownResultException e) {
                log.warn("취소 재시도 결과 불명 orderNumber={}", cancel.getOrderNumber());
            } catch (Exception e) {
                log.error("취소 재시도 실패 orderNumber={}", cancel.getOrderNumber(), e);
            }
        }
    }
}
