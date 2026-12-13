package com.zerodiff.idempotency;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class IdempotencyRepository {

    private final JdbcTemplate jdbc;

    public record Row(String requestHash, String status, Integer responseStatus, String responseBody, Instant lockedUntil) {
    }

    /** 처음 온 요청만 행을 만든다. 동시에 같은 키가 들어와도 PK 덕분에 한 요청만 1을 받는다. */
    public boolean tryInsert(String scope, String key, String requestHash, Instant lockedUntil) {
        int inserted = jdbc.update("""
                INSERT INTO idempotency_record (scope, idempotency_key, request_hash, status, locked_until)
                VALUES (?, ?, ?, 'IN_PROGRESS', ?)
                ON CONFLICT (scope, idempotency_key) DO NOTHING
                """, scope, key, requestHash, Timestamp.from(lockedUntil));
        return inserted == 1;
    }

    public Optional<Row> find(String scope, String key) {
        List<Row> rows = jdbc.query("""
                SELECT request_hash, status, response_status, response_body, locked_until
                  FROM idempotency_record WHERE scope = ? AND idempotency_key = ?
                """, (rs, i) -> new Row(rs.getString(1), rs.getString(2), (Integer) rs.getObject(3),
                rs.getString(4), rs.getTimestamp(5).toInstant()), scope, key);
        return rows.stream().findFirst();
    }

    /** 처리 중에 서버가 죽어 잠금 시간이 지난 요청을 다른 요청이 이어받는다. */
    public boolean tryTakeOver(String scope, String key, Instant now, Instant lockedUntil) {
        return jdbc.update("""
                UPDATE idempotency_record SET locked_until = ?
                 WHERE scope = ? AND idempotency_key = ? AND status = 'IN_PROGRESS' AND locked_until < ?
                """, Timestamp.from(lockedUntil), scope, key, Timestamp.from(now)) == 1;
    }

    public void complete(String scope, String key, int responseStatus, String responseBody) {
        jdbc.update("""
                UPDATE idempotency_record
                   SET status = 'COMPLETED', response_status = ?, response_body = ?, completed_at = now()
                 WHERE scope = ? AND idempotency_key = ?
                """, responseStatus, responseBody, scope, key);
    }

    public void release(String scope, String key) {
        jdbc.update("DELETE FROM idempotency_record WHERE scope = ? AND idempotency_key = ? AND status = 'IN_PROGRESS'",
                scope, key);
    }
}
