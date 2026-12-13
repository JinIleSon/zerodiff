package com.zerodiff.pg;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 토스 결제창(카드사 본인인증) 없이 서버 흐름을 체험하게 해 주는 모의 PG.
 * <p>
 * 실제 PG처럼 동작한다: 인증(IN_PROGRESS) → 승인(DONE) → 부분/전체 취소, 같은 멱등키 재요청 시 첫 결과 반환,
 * 금액이 다르면 거절, 거래 원장 조회. 상태는 DB에 저장해 서버가 재시작돼도 대사가 어긋나지 않는다.
 */
public class SimulatedPgClient implements PgClient {

    public static final String KEY_PREFIX = "sim_";
    public static final String TX_PREFIX = "sim-tx-";

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public SimulatedPgClient(JdbcTemplate jdbc, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    public static boolean owns(String paymentKey) {
        return paymentKey != null && paymentKey.startsWith(KEY_PREFIX);
    }

    /** 결제창 인증이 끝난 상태를 만든다. 실제로는 토스 결제위젯이 하는 일이다. */
    public String authenticate(String orderId, long amount) {
        String paymentKey = KEY_PREFIX + UUID.randomUUID().toString().replace("-", "");
        jdbc.update("insert into sim_pg_payment (payment_key, order_id, status, total_amount, balance_amount) values (?, ?, 'IN_PROGRESS', ?, ?)",
                paymentKey, orderId, amount, amount);
        return paymentKey;
    }

    @Override
    public PgPayment confirm(String paymentKey, String orderId, long amount, String idempotencyKey) {
        return idempotent("confirm:" + idempotencyKey, paymentKey, () -> {
            PgPayment current = lock(paymentKey)
                    .filter(p -> p.orderId().equals(orderId))
                    .orElseThrow(() -> new PgRejectedException("NOT_FOUND_PAYMENT_SESSION", "결제 시간이 만료되어 결제 진행 데이터가 존재하지 않습니다."));
            if (current.totalAmount() != amount) {
                throw new PgRejectedException("INVALID_REQUEST", "결제 금액이 일치하지 않습니다.");
            }
            if (!current.isAwaitingConfirm()) {
                throw new PgRejectedException("ALREADY_PROCESSED_PAYMENT", "이미 처리된 결제입니다.");
            }
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            jdbc.update("update sim_pg_payment set status = 'DONE', approved_at = ? where payment_key = ?",
                    Timestamp.from(now.toInstant()), paymentKey);
            record(paymentKey, orderId, "DONE", amount);
        });
    }

    @Override
    public PgPayment cancel(String paymentKey, String reason, long cancelAmount, String idempotencyKey) {
        return idempotent("cancel:" + idempotencyKey, paymentKey, () -> {
            PgPayment current = lock(paymentKey)
                    .orElseThrow(() -> new PgRejectedException("NOT_FOUND_PAYMENT", "존재하지 않는 결제 정보 입니다."));
            if (!current.isDone() && !current.isPartialCanceled()) {
                throw new PgRejectedException("NOT_CANCELABLE_PAYMENT", "취소 할 수 없는 결제 입니다.");
            }
            if (cancelAmount <= 0 || cancelAmount > current.balanceAmount()) {
                throw new PgRejectedException("NOT_CANCELABLE_AMOUNT", "취소 할 수 없는 금액 입니다.");
            }
            long balance = current.balanceAmount() - cancelAmount;
            String status = balance == 0 ? "CANCELED" : "PARTIAL_CANCELED";
            jdbc.update("update sim_pg_payment set status = ?, balance_amount = ? where payment_key = ?", status, balance, paymentKey);
            record(paymentKey, current.orderId(), status, cancelAmount);
        });
    }

    @Override
    public Optional<PgPayment> findByOrderId(String orderId) {
        return jdbc.query("select * from sim_pg_payment where order_id = ? order by created_at desc limit 1", PAYMENT, orderId)
                .stream().findFirst();
    }

    @Override
    public Optional<PgPayment> findByPaymentKey(String paymentKey) {
        return jdbc.query("select * from sim_pg_payment where payment_key = ?", PAYMENT, paymentKey).stream().findFirst();
    }

    @Override
    public List<PgTransaction> transactions(OffsetDateTime from, OffsetDateTime to, String startingAfter, int limit) {
        long afterId = startingAfter == null ? 0 : Long.parseLong(startingAfter.substring(TX_PREFIX.length()));
        return jdbc.query("""
                        select * from sim_pg_transaction
                        where transaction_at >= ? and transaction_at < ? and id > ?
                        order by id limit ?""",
                (rs, i) -> new PgTransaction(txKey(rs.getLong("id")), rs.getString("payment_key"), rs.getString("order_id"),
                        rs.getString("status"), rs.getLong("amount"),
                        rs.getTimestamp("transaction_at").toInstant().atOffset(ZoneOffset.UTC)),
                Timestamp.from(from.toInstant()), Timestamp.from(to.toInstant()), afterId, limit);
    }

    static String txKey(long id) {
        return TX_PREFIX + String.format("%012d", id);
    }

    private Optional<PgPayment> lock(String paymentKey) {
        return jdbc.query("select * from sim_pg_payment where payment_key = ? for update", PAYMENT, paymentKey).stream().findFirst();
    }

    private void record(String paymentKey, String orderId, String status, long amount) {
        jdbc.update("insert into sim_pg_transaction (payment_key, order_id, status, amount) values (?, ?, ?, ?)",
                paymentKey, orderId, status, amount);
    }

    /**
     * 멱등키가 처음이면 작업을 실행하고 결과(성공/거절)를 남긴다. 이미 있으면 남겨둔 결과를 그대로 돌려준다.
     * 같은 키가 동시에 들어오면 기본키 충돌로 한쪽만 실행된다.
     */
    private PgPayment idempotent(String key, String paymentKey, Runnable action) {
        Optional<PgPayment> replay = replay(key);
        if (replay.isPresent()) {
            return replay.get();
        }
        try {
            return tx.execute(s -> {
                jdbc.update("insert into sim_pg_idempotency (idempotency_key, payment_key) values (?, ?)", key, paymentKey);
                try {
                    action.run();
                } catch (PgRejectedException e) {
                    jdbc.update("update sim_pg_idempotency set error_code = ?, error_message = ? where idempotency_key = ?",
                            e.code(), e.getMessage(), key);
                    return null;
                }
                return findByPaymentKey(paymentKey).orElseThrow();
            }) instanceof PgPayment p ? p : replay(key).orElseThrow();
        } catch (DuplicateKeyException e) {
            return replay(key).orElseThrow(() -> new PgUnknownResultException("모의 PG 처리 중", e));
        }
    }

    private Optional<PgPayment> replay(String key) {
        List<String[]> rows = jdbc.query("select payment_key, error_code, error_message from sim_pg_idempotency where idempotency_key = ?",
                (rs, i) -> new String[]{rs.getString(1), rs.getString(2), rs.getString(3)}, key);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        String[] row = rows.get(0);
        if (row[1] != null) {
            throw new PgRejectedException(row[1], row[2]);
        }
        return findByPaymentKey(row[0]);
    }

    private static final RowMapper<PgPayment> PAYMENT = (rs, i) -> {
        Timestamp approved = rs.getTimestamp("approved_at");
        return new PgPayment(rs.getString("payment_key"), rs.getString("order_id"), rs.getString("status"),
                rs.getLong("total_amount"), rs.getLong("balance_amount"), approved == null ? null : "카드(모의)",
                approved == null ? null : approved.toInstant().atOffset(ZoneOffset.UTC));
    };
}
