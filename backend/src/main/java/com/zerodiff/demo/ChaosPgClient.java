package com.zerodiff.demo;

import com.zerodiff.pg.PgClient;
import com.zerodiff.pg.PgPayment;
import com.zerodiff.pg.PgTransaction;
import com.zerodiff.pg.PgUnknownResultException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.net.SocketTimeoutException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 실제 PG 클라이언트를 감싸 주문별 시연 시나리오에 따라 장애를 주입한다.
 * 운영 코드 경로는 그대로 두고 PG 경계에서만 장애를 흉내 내므로, 복구 로직이 실제와 같은 경로로 동작한다.
 */
@Slf4j
@RequiredArgsConstructor
public class ChaosPgClient implements PgClient {

    private final PgClient delegate;
    private final DemoScenarioStore scenarios;

    @Override
    public PgPayment confirm(String paymentKey, String orderId, long amount, String idempotencyKey) {
        Optional<DemoScenario> scenario = scenarios.consume(orderId);
        if (scenario.isEmpty()) {
            return delegate.confirm(paymentKey, orderId, amount, idempotencyKey);
        }
        switch (scenario.get()) {
            case TIMEOUT_BEFORE_PG -> {
                log.info("[장애 주입] PG 호출 전 타임아웃 orderId={}", orderId);
                throw new PgUnknownResultException("[장애 주입] connect timed out",
                        new SocketTimeoutException("injected"));
            }
            case TIMEOUT_AFTER_APPROVAL -> {
                PgPayment approved = delegate.confirm(paymentKey, orderId, amount, idempotencyKey);
                log.info("[장애 주입] PG 승인({}) 후 응답 유실 orderId={}", approved.status(), orderId);
                throw new PgUnknownResultException("[장애 주입] read timed out",
                        new SocketTimeoutException("injected"));
            }
            default -> {
                return delegate.confirm(paymentKey, orderId, amount, idempotencyKey);
            }
        }
    }

    @Override
    public PgPayment cancel(String paymentKey, String reason, long cancelAmount, String idempotencyKey) {
        return delegate.cancel(paymentKey, reason, cancelAmount, idempotencyKey);
    }

    @Override
    public Optional<PgPayment> findByOrderId(String orderId) {
        return delegate.findByOrderId(orderId);
    }

    @Override
    public Optional<PgPayment> findByPaymentKey(String paymentKey) {
        return delegate.findByPaymentKey(paymentKey);
    }

    @Override
    public List<PgTransaction> transactions(OffsetDateTime from, OffsetDateTime to, String startingAfter, int limit) {
        return delegate.transactions(from, to, startingAfter, limit);
    }
}
