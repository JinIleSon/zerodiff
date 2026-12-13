package com.zerodiff;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentConfirmConcurrencyTest extends IntegrationTestSupport {

    private static final int THREADS = 20;

    @Test
    @DisplayName("같은 멱등키로 승인 요청 20건이 동시에 와도 PG 승인은 1번만 호출된다")
    void sameIdempotencyKey() throws Exception {
        String order = createOrder(2, 1);
        String paymentKey = authenticate(order, 59000);

        List<Integer> statuses = runConcurrently(() -> confirm("same-key", order, paymentKey, 59000).getStatusCode().value());

        assertThat(fakePg.confirmCalls()).isEqualTo(1);
        assertThat(statuses).allMatch(s -> s == 200 || s == 409);
        assertThat(statuses).contains(200);
        assertThat(payment(order).get("status")).isEqualTo("DONE");
    }

    @Test
    @DisplayName("서로 다른 멱등키로 20건이 동시에 와도(새로고침·다른 탭) 조건부 상태 전이로 PG 승인은 1번만 호출된다")
    void differentIdempotencyKeys() throws Exception {
        String order = createOrder(2, 1);
        String paymentKey = authenticate(order, 59000);

        List<Integer> statuses = new ArrayList<>();
        int[] seq = {0};
        statuses.addAll(runConcurrently(() -> {
            String key;
            synchronized (seq) {
                key = "key-" + seq[0]++;
            }
            return confirm(key, order, paymentKey, 59000).getStatusCode().value();
        }));

        assertThat(fakePg.confirmCalls()).isEqualTo(1);
        assertThat(statuses).doesNotContain(500);
        assertThat(payment(order).get("status")).isEqualTo("DONE");
    }

    @Test
    @DisplayName("같은 키를 다른 금액으로 재사용하면 422로 거절한다")
    void keyReuseWithDifferentBody() {
        String order = createOrder(2, 1);
        String paymentKey = authenticate(order, 59000);
        confirm("k1", order, paymentKey, 59000);

        ResponseEntity<Map> reused = confirm("k1", order, paymentKey, 1000);

        assertThat(reused.getStatusCode().value()).isEqualTo(422);
    }

    @Test
    @DisplayName("같은 키로 다시 보내면 저장된 응답을 재생하고 Idempotent-Replayed 헤더를 붙인다")
    void replay() {
        String order = createOrder(2, 1);
        String paymentKey = authenticate(order, 59000);
        confirm("k1", order, paymentKey, 59000);

        ResponseEntity<Map> replayed = confirm("k1", order, paymentKey, 59000);

        assertThat(replayed.getStatusCode().value()).isEqualTo(200);
        assertThat(replayed.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("true");
        assertThat(fakePg.confirmCalls()).isEqualTo(1);
    }

    @Test
    @DisplayName("클라이언트가 보낸 금액이 주문 금액과 다르면 PG를 호출하지 않고 거절한다")
    void amountTampering() {
        String order = createOrder(2, 1);
        String paymentKey = authenticate(order, 100);

        ResponseEntity<Map> response = confirm("k1", order, paymentKey, 100);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().get("code")).isEqualTo("AMOUNT_MISMATCH");
        assertThat(fakePg.confirmCalls()).isZero();
    }

    private <T> List<T> runConcurrently(Callable<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                return task.call();
            }));
        }
        start.countDown();
        List<T> results = new ArrayList<>();
        for (Future<T> f : futures) {
            results.add(f.get());
        }
        pool.shutdown();
        return results;
    }
}
