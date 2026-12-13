package com.zerodiff.pg;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 메모리에서 동작하는 가짜 PG. 테스트와 네트워크 없는 로컬 개발용.
 * 실제 PG처럼 멱등키가 같으면 처음 결과를 그대로 돌려준다.
 */
public class FakePgClient implements PgClient {

    private final Map<String, PgPayment> paymentsByKey = new ConcurrentHashMap<>();
    private final Map<String, Object> idempotentResults = new ConcurrentHashMap<>();
    private final List<PgTransaction> ledger = new ArrayList<>();
    private final AtomicInteger confirmCalls = new AtomicInteger();
    private final AtomicInteger cancelCalls = new AtomicInteger();

    /** 결제창 인증이 끝난 상태를 흉내 낸다. (실제로는 프론트의 결제위젯이 만든다) */
    public void authenticate(String paymentKey, String orderId, long amount) {
        paymentsByKey.put(paymentKey, new PgPayment(paymentKey, orderId, "IN_PROGRESS", amount, amount, null, null));
    }

    @Override
    public PgPayment confirm(String paymentKey, String orderId, long amount, String idempotencyKey) {
        return (PgPayment) idempotent("confirm:" + idempotencyKey, () -> {
            confirmCalls.incrementAndGet();
            PgPayment current = paymentsByKey.get(paymentKey);
            if (current == null || !current.orderId().equals(orderId)) {
                throw new PgRejectedException("NOT_FOUND_PAYMENT_SESSION", "결제 시간이 만료되어 결제 진행 데이터가 존재하지 않습니다.");
            }
            if (current.totalAmount() != amount) {
                throw new PgRejectedException("INVALID_REQUEST", "결제 금액이 일치하지 않습니다.");
            }
            if (!current.isAwaitingConfirm()) {
                throw new PgRejectedException("ALREADY_PROCESSED_PAYMENT", "이미 처리된 결제입니다.");
            }
            OffsetDateTime now = OffsetDateTime.now();
            PgPayment done = new PgPayment(paymentKey, orderId, "DONE", amount, amount, "카드", now);
            paymentsByKey.put(paymentKey, done);
            record(new PgTransaction("tx-" + ledgerSize(), paymentKey, orderId, "DONE", amount, now));
            return done;
        });
    }

    @Override
    public PgPayment cancel(String paymentKey, String reason, long cancelAmount, String idempotencyKey) {
        return (PgPayment) idempotent("cancel:" + idempotencyKey, () -> {
            cancelCalls.incrementAndGet();
            PgPayment current = paymentsByKey.get(paymentKey);
            if (current == null) {
                throw new PgRejectedException("NOT_FOUND_PAYMENT", "존재하지 않는 결제 정보 입니다.");
            }
            if (cancelAmount > current.balanceAmount()) {
                throw new PgRejectedException("NOT_CANCELABLE_AMOUNT", "취소 할 수 없는 금액 입니다.");
            }
            long balance = current.balanceAmount() - cancelAmount;
            String status = balance == 0 ? "CANCELED" : "PARTIAL_CANCELED";
            PgPayment updated = new PgPayment(paymentKey, current.orderId(), status, current.totalAmount(), balance,
                    current.method(), current.approvedAt());
            paymentsByKey.put(paymentKey, updated);
            record(new PgTransaction("tx-" + ledgerSize(), paymentKey, current.orderId(), status, cancelAmount,
                    OffsetDateTime.now()));
            return updated;
        });
    }

    @Override
    public Optional<PgPayment> findByOrderId(String orderId) {
        return paymentsByKey.values().stream().filter(p -> p.orderId().equals(orderId)).findFirst();
    }

    @Override
    public Optional<PgPayment> findByPaymentKey(String paymentKey) {
        return Optional.ofNullable(paymentsByKey.get(paymentKey));
    }

    @Override
    public synchronized List<PgTransaction> transactions(OffsetDateTime from, OffsetDateTime to, String startingAfter, int limit) {
        List<PgTransaction> inRange = ledger.stream()
                .filter(t -> !t.transactionAt().isBefore(from) && t.transactionAt().isBefore(to))
                .sorted(Comparator.comparing(PgTransaction::transactionKey))
                .toList();
        int start = 0;
        if (startingAfter != null) {
            for (int i = 0; i < inRange.size(); i++) {
                if (inRange.get(i).transactionKey().equals(startingAfter)) {
                    start = i + 1;
                }
            }
        }
        return inRange.subList(start, Math.min(inRange.size(), start + limit));
    }

    /** 테스트용: PG 쪽 상태를 직접 바꿔 우리 DB와 어긋나게 만든다. */
    public void overwrite(PgPayment payment) {
        paymentsByKey.put(payment.paymentKey(), payment);
    }

    public int confirmCalls() {
        return confirmCalls.get();
    }

    public int cancelCalls() {
        return cancelCalls.get();
    }

    public void reset() {
        paymentsByKey.clear();
        idempotentResults.clear();
        synchronized (this) {
            ledger.clear();
        }
        confirmCalls.set(0);
        cancelCalls.set(0);
    }

    private synchronized void record(PgTransaction tx) {
        ledger.add(tx);
    }

    private synchronized int ledgerSize() {
        return ledger.size();
    }

    private Object idempotent(String key, java.util.function.Supplier<Object> action) {
        Object result = idempotentResults.computeIfAbsent(key, k -> {
            try {
                return action.get();
            } catch (RuntimeException e) {
                return e;
            }
        });
        if (result instanceof RuntimeException e) {
            throw e;
        }
        return result;
    }
}
