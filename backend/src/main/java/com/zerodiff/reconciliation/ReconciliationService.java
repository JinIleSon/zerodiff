package com.zerodiff.reconciliation;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.order.OrderNumberGenerator;
import com.zerodiff.payment.CancelStatus;
import com.zerodiff.payment.Payment;
import com.zerodiff.payment.PaymentCancelRepository;
import com.zerodiff.payment.PaymentEventSource;
import com.zerodiff.payment.PaymentEventType;
import com.zerodiff.payment.PaymentHistory;
import com.zerodiff.payment.PaymentRepository;
import com.zerodiff.payment.PaymentStatus;
import com.zerodiff.payment.PaymentSyncService;
import com.zerodiff.pg.PgClient;
import com.zerodiff.pg.PgPayment;
import com.zerodiff.pg.PgTransaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 대사(reconciliation): 하루치 PG 거래내역과 우리 결제 기록을 맞춰본다.
 * <ol>
 *     <li>PG 거래내역 API를 끝까지 페이지 조회해 이 서비스 주문(접두사)의 paymentKey를 모은다.</li>
 *     <li>같은 날 우리 DB에서 paymentKey가 있는 결제를 모아 합친다.</li>
 *     <li>paymentKey마다 PG 단건 조회 결과와 우리 상태·금액·잔액을 비교해 불일치를 기록한다.</li>
 * </ol>
 * 불일치는 자동으로 고치지 않고 기록만 한다. 조치(resolve)는 관리자가 PG 기준으로 맞추거나 수동 확인으로 넘긴다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconciliationService {

    static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final int PAGE_SIZE = 1000;

    private final PgClient pgClient;
    private final PaymentRepository paymentRepository;
    private final PaymentCancelRepository cancelRepository;
    private final PaymentSyncService syncService;
    private final PaymentHistory history;
    private final ReconciliationRunRepository runRepository;
    private final ReconciliationItemRepository itemRepository;
    private final OrderNumberGenerator orderNumberGenerator;
    private final TransactionTemplate tx;

    @Scheduled(cron = "${zerodiff.reconciliation.cron:0 0 4 * * *}", zone = "Asia/Seoul")
    public void runDaily() {
        run(LocalDate.now(KST).minusDays(1), "SCHEDULED");
    }

    public ReconciliationRun run(LocalDate date, String trigger) {
        ReconciliationRun run = runRepository.save(ReconciliationRun.start(date, trigger));
        try {
            OffsetDateTime from = date.atStartOfDay(KST).toOffsetDateTime();
            OffsetDateTime to = date.plusDays(1).atStartOfDay(KST).toOffsetDateTime();

            Set<String> pgKeys = collectPgPaymentKeys(from, to);
            Map<String, Payment> internal = new HashMap<>();
            for (Payment p : paymentRepository.findWithPaymentKeyCreatedBetween(from.toInstant(), to.toInstant())) {
                internal.put(p.getPaymentKey(), p);
            }
            Set<String> keys = new LinkedHashSet<>(pgKeys);
            keys.addAll(internal.keySet());

            int matched = 0;
            int skipped = 0;
            List<ReconciliationItem> mismatches = new ArrayList<>();
            for (String key : keys) {
                Payment ours = internal.containsKey(key) ? internal.get(key) : paymentRepository.findByPaymentKey(key).orElse(null);
                if (ours != null && hasCancelInFlight(ours)) {
                    skipped++;
                    continue;
                }
                PgPayment pg = pgClient.findByPaymentKey(key).orElse(null);
                Optional<MismatchType> type = compare(ours, pg);
                if (type.isEmpty()) {
                    matched++;
                } else {
                    mismatches.add(ReconciliationItem.of(run.getId(), key, type.get(), ours, pg));
                }
            }

            int pgCount = pgKeys.size();
            int matchedCount = matched;
            int skippedCount = skipped;
            return tx.execute(s -> {
                itemRepository.saveAll(mismatches);
                for (ReconciliationItem item : mismatches) {
                    if (item.getOrderNumber() != null) {
                        paymentRepository.findByOrderNumber(item.getOrderNumber()).ifPresent(p ->
                                history.record(p, PaymentEventType.RECONCILIATION_MISMATCH, PaymentEventSource.RECONCILIATION,
                                        item.getMismatchType() + " (우리 " + item.getInternalStatus() + "/" + item.getInternalBalance()
                                                + ", PG " + item.getPgStatus() + "/" + item.getPgBalance() + ")"));
                    }
                }
                ReconciliationRun r = runRepository.findById(run.getId()).orElseThrow();
                r.complete(pgCount, internal.size(), matchedCount, mismatches.size(), skippedCount);
                log.info("대사 완료 date={} pg={} internal={} matched={} mismatch={} skipped={}",
                        date, pgCount, internal.size(), matchedCount, mismatches.size(), skippedCount);
                return r;
            });
        } catch (Exception e) {
            log.error("대사 실패 date={}", date, e);
            return tx.execute(s -> {
                ReconciliationRun r = runRepository.findById(run.getId()).orElseThrow();
                r.fail(e.getMessage());
                return r;
            });
        }
    }

    /** 불일치 1건 조치. PG를 기준으로 맞출 수 있는 것만 자동 반영하고, 금액 문제는 수동 확인으로 넘긴다. */
    public ReconciliationItem resolve(Long itemId) {
        ReconciliationItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST, "대사 항목이 없습니다."));
        if (item.isResolved()) {
            return item;
        }
        Optional<Payment> ours = paymentRepository.findByPaymentKey(item.getPaymentKey());
        String resolution;
        switch (item.getMismatchType()) {
            case STATUS_MISMATCH, BALANCE_MISMATCH -> {
                PgPayment pg = pgClient.findByPaymentKey(item.getPaymentKey())
                        .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST, "PG에서 결제를 찾을 수 없습니다."));
                Payment synced = syncService.sync(ours.orElseThrow().getId(), pg, PaymentEventSource.RECONCILIATION);
                resolution = "PG 기준으로 동기화: " + synced.getStatus() + ", 잔액 " + synced.getBalanceAmount();
            }
            case AMOUNT_MISMATCH, MISSING_AT_PG -> {
                ours.ifPresent(p -> syncService.flagManualReview(p.getId(),
                        "대사 불일치(" + item.getMismatchType() + ") 수동 확인", PaymentEventSource.RECONCILIATION));
                resolution = "자동 조치 불가, 수동 확인 대상으로 표시";
            }
            default -> resolution = "우리 DB에 없는 PG 결제. PG 관리자 화면에서 확인 필요";
        }
        return tx.execute(s -> {
            ReconciliationItem i = itemRepository.findById(itemId).orElseThrow();
            i.resolve(resolution);
            return i;
        });
    }

    static Optional<MismatchType> compare(Payment ours, PgPayment pg) {
        if (ours == null) {
            return Optional.of(MismatchType.MISSING_INTERNALLY);
        }
        if (pg == null) {
            return ours.getStatus().isPaid() ? Optional.of(MismatchType.MISSING_AT_PG) : Optional.empty();
        }
        if (ours.getAmount() != pg.totalAmount()) {
            return Optional.of(MismatchType.AMOUNT_MISMATCH);
        }
        if (ours.getStatus() != expectedStatus(pg)) {
            return Optional.of(MismatchType.STATUS_MISMATCH);
        }
        if (ours.getStatus().isPaid() || ours.getStatus() == PaymentStatus.CANCELED) {
            if (ours.getBalanceAmount() != pg.balanceAmount()) {
                return Optional.of(MismatchType.BALANCE_MISMATCH);
            }
        }
        return Optional.empty();
    }

    private static PaymentStatus expectedStatus(PgPayment pg) {
        if (pg.isDone()) {
            return PaymentStatus.DONE;
        }
        if (pg.isPartialCanceled()) {
            return PaymentStatus.PARTIAL_CANCELED;
        }
        if (pg.isCanceled()) {
            return PaymentStatus.CANCELED;
        }
        if (pg.isTerminallyFailed()) {
            return PaymentStatus.ABORTED;
        }
        return PaymentStatus.IN_PROGRESS;
    }

    private boolean hasCancelInFlight(Payment payment) {
        return cancelRepository.existsByPaymentIdAndStatusIn(payment.getId(),
                List.of(CancelStatus.REQUESTED, CancelStatus.UNKNOWN));
    }

    private Set<String> collectPgPaymentKeys(OffsetDateTime from, OffsetDateTime to) {
        Set<String> keys = new LinkedHashSet<>();
        String cursor = null;
        while (true) {
            List<PgTransaction> page = pgClient.transactions(from, to, cursor, PAGE_SIZE);
            for (PgTransaction t : page) {
                // 공개 테스트 키는 여러 사람이 함께 쓴다. 이 서비스가 만든 주문번호만 대상으로 한다.
                if (t.orderId() != null && t.orderId().startsWith(orderNumberGenerator.prefix())) {
                    keys.add(t.paymentKey());
                }
            }
            if (page.size() < PAGE_SIZE) {
                return keys;
            }
            cursor = page.get(page.size() - 1).transactionKey();
        }
    }
}
