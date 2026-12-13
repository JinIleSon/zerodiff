package com.zerodiff.pg;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 결제사(PG) 연동 경계.
 * <ul>
 *     <li>{@link PgRejectedException}: PG가 명확히 거절함. 재시도해도 결과가 같다.</li>
 *     <li>{@link PgUnknownResultException}: 타임아웃·5xx·네트워크 오류. 승인됐는지 아닌지 모른다.</li>
 * </ul>
 * 두 경우를 구분하는 것이 이 프로젝트의 출발점이다.
 */
public interface PgClient {

    PgPayment confirm(String paymentKey, String orderId, long amount, String idempotencyKey);

    PgPayment cancel(String paymentKey, String reason, long cancelAmount, String idempotencyKey);

    Optional<PgPayment> findByOrderId(String orderId);

    Optional<PgPayment> findByPaymentKey(String paymentKey);

    /** 기간 내 거래를 한 페이지 조회한다. startingAfter는 이전 페이지 마지막 transactionKey. */
    List<PgTransaction> transactions(OffsetDateTime from, OffsetDateTime to, String startingAfter, int limit);
}
