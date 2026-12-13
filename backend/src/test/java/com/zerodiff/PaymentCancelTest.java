package com.zerodiff;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentCancelTest extends IntegrationTestSupport {

    @Test
    @DisplayName("잔액 98,000원에 30,000원 부분 취소 10건이 동시에 와도 3건만 성공하고 잔액이 음수가 되지 않는다")
    void concurrentPartialCancels() throws Exception {
        String order = createOrder(4, 1); // 98,000
        String paymentKey = authenticate(order, 98000);
        confirm("k1", order, paymentKey, 98000);

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            String key = "cancel-" + i;
            futures.add(pool.submit(() -> {
                start.await();
                return cancel(key, order, 30000L).getStatusCode().value();
            }));
        }
        start.countDown();
        int succeeded = 0;
        for (Future<Integer> f : futures) {
            if (f.get() == 200) {
                succeeded++;
            }
        }
        pool.shutdown();

        assertThat(succeeded).isEqualTo(3);
        assertThat(((Number) payment(order).get("balanceAmount")).longValue()).isEqualTo(8000);
        assertThat(fakePg.findByPaymentKey(paymentKey).orElseThrow().balanceAmount()).isEqualTo(8000);
    }

    @Test
    @DisplayName("부분 취소 후 남은 금액을 전액 취소하면 CANCELED가 되고, 이후 취소는 거절한다")
    void partialThenFull() {
        String order = createOrder(2, 2); // 118,000
        String paymentKey = authenticate(order, 118000);
        confirm("k1", order, paymentKey, 118000);

        assertThat(cancel("c1", order, 18000L).getBody().get("status")).isEqualTo("PARTIAL_CANCELED");
        assertThat(cancel("c2", order, null).getBody().get("status")).isEqualTo("CANCELED");
        assertThat(cancel("c3", order, 1000L).getBody().get("code")).isEqualTo("INVALID_PAYMENT_STATE");
    }

    @Test
    @DisplayName("같은 취소 요청을 같은 멱등키로 다시 보내도 PG 취소는 한 번이다")
    void cancelReplay() {
        String order = createOrder(2, 2);
        String paymentKey = authenticate(order, 118000);
        confirm("k1", order, paymentKey, 118000);

        cancel("same", order, 10000L);
        cancel("same", order, 10000L);

        assertThat(fakePg.cancelCalls()).isEqualTo(1);
        assertThat(((Number) payment(order).get("balanceAmount")).longValue()).isEqualTo(108000);
    }
}
