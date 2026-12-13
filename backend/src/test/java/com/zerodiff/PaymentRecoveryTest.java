package com.zerodiff;

import com.zerodiff.demo.DemoScenario;
import com.zerodiff.payment.PaymentRecoveryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentRecoveryTest extends IntegrationTestSupport {

    @Autowired
    PaymentRecoveryService recoveryService;

    @Test
    @DisplayName("PG는 승인했는데 응답이 끊기면 결과 불명(202)으로 두고, 복구 스케줄러가 PG 조회로 DONE을 확정한다")
    void timeoutAfterApproval() {
        String order = createOrder(7, 2);
        scenario(order, DemoScenario.TIMEOUT_AFTER_APPROVAL);
        String paymentKey = authenticate(order, 50000);

        ResponseEntity<Map> response = confirm("k1", order, paymentKey, 50000);
        assertThat(response.getStatusCode().value()).isEqualTo(202);
        assertThat(payment(order).get("status")).isEqualTo("UNKNOWN");

        dueNow(order);
        recoveryService.recoverDue();

        assertThat(payment(order).get("status")).isEqualTo("DONE");
        assertThat(fakePg.confirmCalls()).isEqualTo(1);
        assertThat(orderStatus(order)).isEqualTo("PAID");
    }

    @Test
    @DisplayName("요청이 PG에 닿기 전에 끊기면 복구 스케줄러가 같은 멱등키로 승인을 다시 요청해 완료한다")
    void timeoutBeforePg() {
        String order = createOrder(7, 2);
        scenario(order, DemoScenario.TIMEOUT_BEFORE_PG);
        String paymentKey = authenticate(order, 50000);

        assertThat(confirm("k1", order, paymentKey, 50000).getStatusCode().value()).isEqualTo(202);
        assertThat(fakePg.confirmCalls()).isZero();

        dueNow(order);
        recoveryService.recoverDue();

        assertThat(payment(order).get("status")).isEqualTo("DONE");
        assertThat(fakePg.confirmCalls()).isEqualTo(1);
    }

    @Test
    @DisplayName("복구 중 같은 결제를 여러 번 돌려도 PG 승인은 한 번이다(PG 멱등키 고정)")
    void recoveryIsIdempotent() {
        String order = createOrder(7, 2);
        scenario(order, DemoScenario.TIMEOUT_BEFORE_PG);
        String paymentKey = authenticate(order, 50000);
        confirm("k1", order, paymentKey, 50000);

        for (int i = 0; i < 3; i++) {
            dueNow(order);
            recoveryService.recoverDue();
        }

        assertThat(fakePg.confirmCalls()).isEqualTo(1);
        assertThat(payment(order).get("status")).isEqualTo("DONE");
    }

    private void dueNow(String order) {
        jdbc.update("update payment set next_check_at = now() - interval '1 second' where order_number = ?", order);
    }

    private String orderStatus(String order) {
        return (String) rest.getForObject("/api/orders/" + order, Map.class).get("status");
    }
}
