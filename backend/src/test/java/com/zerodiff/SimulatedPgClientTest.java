package com.zerodiff;

import com.zerodiff.pg.FakePgClient;
import com.zerodiff.pg.PgPayment;
import com.zerodiff.pg.PgRejectedException;
import com.zerodiff.pg.PgTransaction;
import com.zerodiff.pg.RoutingPgClient;
import com.zerodiff.pg.SimulatedPgClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 토스 결제창 없이 체험하는 모의 PG가 실제 PG처럼 동작하는지 */
class SimulatedPgClientTest extends IntegrationTestSupport {

    @Autowired
    PlatformTransactionManager txManager;

    SimulatedPgClient sim;

    @BeforeEach
    void setUpSim() {
        jdbc.execute("truncate sim_pg_payment, sim_pg_transaction, sim_pg_idempotency");
        sim = new SimulatedPgClient(jdbc, new TransactionTemplate(txManager));
    }

    @Test
    void 같은_멱등키로_승인을_다시_보내면_첫_결과를_돌려주고_원장에는_한_번만_남는다() {
        String key = sim.authenticate("zd-sim-1", 59_000);

        PgPayment first = sim.confirm(key, "zd-sim-1", 59_000, "idem-1");
        PgPayment again = sim.confirm(key, "zd-sim-1", 59_000, "idem-1");

        assertThat(first.status()).isEqualTo("DONE");
        assertThat(again).isEqualTo(first);
        assertThat(jdbc.queryForObject("select count(*) from sim_pg_transaction", Integer.class)).isEqualTo(1);
    }

    @Test
    void 동시에_같은_멱등키로_승인해도_한_번만_처리된다() throws Exception {
        String key = sim.authenticate("zd-sim-2", 30_000);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Callable<PgPayment>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(() -> sim.confirm(key, "zd-sim-2", 30_000, "idem-2"));
        }
        for (Future<PgPayment> f : pool.invokeAll(calls)) {
            assertThat(f.get().status()).isEqualTo("DONE");
        }
        pool.shutdown();
        assertThat(jdbc.queryForObject("select count(*) from sim_pg_transaction", Integer.class)).isEqualTo(1);
    }

    @Test
    void 금액이_다르면_거절하고_같은_멱등키_재요청도_같은_거절을_돌려준다() {
        String key = sim.authenticate("zd-sim-3", 59_000);

        assertThatThrownBy(() -> sim.confirm(key, "zd-sim-3", 58_000, "idem-3"))
                .isInstanceOf(PgRejectedException.class).hasMessageContaining("금액");
        assertThatThrownBy(() -> sim.confirm(key, "zd-sim-3", 58_000, "idem-3"))
                .isInstanceOf(PgRejectedException.class).hasMessageContaining("금액");
        assertThat(sim.findByPaymentKey(key).orElseThrow().status()).isEqualTo("IN_PROGRESS");
    }

    @Test
    void 부분_취소_후_잔액보다_큰_취소는_거절된다() {
        String key = sim.authenticate("zd-sim-4", 50_000);
        sim.confirm(key, "zd-sim-4", 50_000, "idem-4");

        PgPayment partial = sim.cancel(key, "부분 환불", 20_000, "cancel-1");
        assertThat(partial.status()).isEqualTo("PARTIAL_CANCELED");
        assertThat(partial.balanceAmount()).isEqualTo(30_000);

        assertThatThrownBy(() -> sim.cancel(key, "초과 환불", 40_000, "cancel-2"))
                .isInstanceOf(PgRejectedException.class);
        assertThat(sim.cancel(key, "나머지 환불", 30_000, "cancel-3").status()).isEqualTo("CANCELED");
    }

    @Test
    void 라우터는_접두어로_PG를_고르고_거래_원장은_토스_다음에_모의_PG를_이어서_넘긴다() {
        FakePgClient toss = new FakePgClient();
        toss.authenticate("toss_a", "zd-toss-1", 10_000);
        toss.confirm("toss_a", "zd-toss-1", 10_000, "t-1");
        RoutingPgClient router = new RoutingPgClient(toss, sim);

        String simKey = sim.authenticate("zd-sim-5", 20_000);
        router.confirm(simKey, "zd-sim-5", 20_000, "s-1");
        router.cancel(simKey, "환불", 20_000, "s-2");

        assertThat(router.findByPaymentKey(simKey).orElseThrow().status()).isEqualTo("CANCELED");
        assertThat(router.findByPaymentKey("toss_a").orElseThrow().status()).isEqualTo("DONE");
        assertThat(router.findByOrderId("zd-toss-1")).isPresent();

        OffsetDateTime from = OffsetDateTime.now().minusHours(1);
        OffsetDateTime to = OffsetDateTime.now().plusHours(1);
        List<String> keys = new ArrayList<>();
        String after = null;
        while (true) {
            List<PgTransaction> page = router.transactions(from, to, after, 2);
            if (page.isEmpty()) break;
            page.forEach(t -> keys.add(t.paymentKey() + ":" + t.status()));
            after = page.get(page.size() - 1).transactionKey();
        }
        assertThat(keys).containsExactly("toss_a:DONE", simKey + ":DONE", simKey + ":CANCELED");
    }
}
