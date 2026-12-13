package com.zerodiff.payment;

import com.zerodiff.pg.PgClient;
import com.zerodiff.pg.PgPayment;
import com.zerodiff.pg.PgRejectedException;
import com.zerodiff.pg.PgUnknownResultException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 결과 불명 결제 복구.
 * <ol>
 *     <li>PG에 주문번호로 결제를 조회한다.</li>
 *     <li>PG가 승인 완료/취소/실패라고 하면 그대로 맞춘다.</li>
 *     <li>PG가 "인증만 되고 승인 전(IN_PROGRESS)"이라고 하면 같은 멱등키로 승인을 다시 요청한다. 이중 승인 위험이 없다.</li>
 *     <li>확정하지 못하면 지수 백오프로 다시 확인하고, 횟수를 넘기면 수동 확인 대상으로 올린다.</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentRecoveryService {

    static final int MAX_CHECKS = 8;
    static final int NOT_FOUND_ABORT_AFTER = 3;
    private static final Duration STALE_IN_PROGRESS = Duration.ofMinutes(2);
    private static final Duration CLAIM_LEASE = Duration.ofSeconds(60);
    private static final Duration BASE_BACKOFF = Duration.ofSeconds(10);
    private static final Duration MAX_BACKOFF = Duration.ofMinutes(10);

    private final PaymentRepository paymentRepository;
    private final PaymentSyncService syncService;
    private final PgClient pgClient;

    @Scheduled(fixedDelayString = "${zerodiff.recovery.interval:10s}", initialDelayString = "${zerodiff.recovery.initial-delay:15s}")
    public void scheduled() {
        try {
            recoverDue();
        } catch (Exception e) {
            log.error("결제 복구 스케줄 실패", e);
        }
    }

    /** @return 이번 실행에서 처리를 시도한 결제 수 */
    public int recoverDue() {
        Instant now = Instant.now();
        List<Payment> candidates = paymentRepository.findRecoveryCandidates(now, now.minus(STALE_IN_PROGRESS),
                PageRequest.of(0, 20));
        int handled = 0;
        for (Payment candidate : candidates) {
            if (paymentRepository.claimForRecovery(candidate.getId(), now, now.plus(CLAIM_LEASE)) == 0) {
                continue; // 다른 인스턴스가 먼저 가져갔다
            }
            Payment claimed = paymentRepository.findById(candidate.getId()).orElseThrow();
            recover(claimed);
            handled++;
        }
        return handled;
    }

    void recover(Payment payment) {
        Long id = payment.getId();
        int attempt = payment.getCheckCount();
        try {
            Optional<PgPayment> found = pgClient.findByOrderId(payment.getOrderNumber());
            if (found.isEmpty()) {
                if (attempt >= NOT_FOUND_ABORT_AFTER) {
                    syncService.abort(id, "PG_PAYMENT_NOT_FOUND", "PG에 결제 기록이 없음", PaymentEventSource.RECOVERY);
                } else {
                    retryLater(payment, attempt, "PG에 아직 결제 기록 없음");
                }
                return;
            }

            PgPayment pg = found.get();
            if (pg.isAwaitingConfirm() && payment.getPaymentKey() != null) {
                retryConfirm(payment, pg);
                return;
            }
            if (pg.isDone() || pg.isCanceled() || pg.isPartialCanceled() || pg.isTerminallyFailed()) {
                syncService.sync(id, pg, PaymentEventSource.RECOVERY);
                return;
            }
            retryLater(payment, attempt, "PG 상태 " + pg.status());
        } catch (PgUnknownResultException e) {
            retryLater(payment, attempt, "PG 조회 실패: " + e.getMessage());
        }
    }

    private void retryConfirm(Payment payment, PgPayment pg) {
        try {
            PgPayment confirmed = pgClient.confirm(payment.getPaymentKey(), payment.getOrderNumber(),
                    payment.getAmount(), PaymentConfirmService.confirmIdempotencyKey(payment.getOrderNumber()));
            syncService.sync(payment.getId(), confirmed, PaymentEventSource.RECOVERY);
        } catch (PgRejectedException e) {
            syncService.abort(payment.getId(), e.code(), e.getMessage(), PaymentEventSource.RECOVERY);
        } catch (PgUnknownResultException e) {
            retryLater(payment, payment.getCheckCount(), "승인 재요청 결과 불명: " + e.getMessage());
        }
    }

    private void retryLater(Payment payment, int attempt, String note) {
        if (attempt >= MAX_CHECKS) {
            syncService.flagManualReview(payment.getId(), "자동 복구 " + attempt + "회 실패: " + note, PaymentEventSource.RECOVERY);
            log.warn("결제 수동 확인 필요 orderNumber={} note={}", payment.getOrderNumber(), note);
            return;
        }
        syncService.reschedule(payment.getId(), Instant.now().plus(backoff(attempt)), note, PaymentEventSource.RECOVERY);
    }

    static Duration backoff(int attempt) {
        long factor = 1L << Math.min(Math.max(attempt - 1, 0), 10);
        Duration d = BASE_BACKOFF.multipliedBy(factor);
        return d.compareTo(MAX_BACKOFF) > 0 ? MAX_BACKOFF : d;
    }
}
