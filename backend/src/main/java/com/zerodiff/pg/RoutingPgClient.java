package com.zerodiff.pg;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 실제 토스페이먼츠와 모의 PG를 나란히 쓰는 라우터. paymentKey 접두어(sim_)로 어느 PG의 결제인지 가른다.
 * 거래 원장은 토스 → 모의 PG 순서로 이어서 페이지를 넘긴다.
 */
public class RoutingPgClient implements PgClient {

    private final PgClient toss;
    private final SimulatedPgClient sim;

    public RoutingPgClient(PgClient toss, SimulatedPgClient sim) {
        this.toss = toss;
        this.sim = sim;
    }

    private PgClient of(String paymentKey) {
        return SimulatedPgClient.owns(paymentKey) ? sim : toss;
    }

    @Override
    public PgPayment confirm(String paymentKey, String orderId, long amount, String idempotencyKey) {
        return of(paymentKey).confirm(paymentKey, orderId, amount, idempotencyKey);
    }

    @Override
    public PgPayment cancel(String paymentKey, String reason, long cancelAmount, String idempotencyKey) {
        return of(paymentKey).cancel(paymentKey, reason, cancelAmount, idempotencyKey);
    }

    @Override
    public Optional<PgPayment> findByOrderId(String orderId) {
        return sim.findByOrderId(orderId).or(() -> toss.findByOrderId(orderId));
    }

    @Override
    public Optional<PgPayment> findByPaymentKey(String paymentKey) {
        return of(paymentKey).findByPaymentKey(paymentKey);
    }

    @Override
    public List<PgTransaction> transactions(OffsetDateTime from, OffsetDateTime to, String startingAfter, int limit) {
        if (startingAfter != null && startingAfter.startsWith(SimulatedPgClient.TX_PREFIX)) {
            return sim.transactions(from, to, startingAfter, limit);
        }
        List<PgTransaction> page = new ArrayList<>(toss.transactions(from, to, startingAfter, limit));
        if (page.size() < limit) {
            page.addAll(sim.transactions(from, to, null, limit - page.size()));
        }
        return page;
    }
}
