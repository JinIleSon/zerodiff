package com.zerodiff;

import com.zerodiff.demo.DemoScenario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookAndReconciliationTest extends IntegrationTestSupport {

    @Test
    @DisplayName("웹훅 본문이 위조돼도 PG를 다시 조회한 상태만 반영한다. 같은 본문 재전송은 한 번만 처리한다")
    void webhookUsesPgAsSourceOfTruth() {
        String order = createOrder(7, 2);
        scenario(order, DemoScenario.TIMEOUT_AFTER_APPROVAL);
        String paymentKey = authenticate(order, 50000);
        confirm("k1", order, paymentKey, 50000);

        String forged = """
                {"eventType":"PAYMENT_STATUS_CHANGED","data":{"paymentKey":"%s","orderId":"%s","status":"CANCELED"}}
                """.formatted(paymentKey, order);
        assertThat(webhook(forged)).isEqualTo(200);
        assertThat(webhook(forged)).isEqualTo(200);

        assertThat(payment(order).get("status")).isEqualTo("DONE");
        assertThat(jdbc.queryForObject("select count(*) from webhook_event", Integer.class)).isEqualTo(1);
    }

    @Test
    @DisplayName("PG에서만 취소된 결제를 대사가 STATUS_MISMATCH로 잡고, 조치하면 PG 기준으로 맞춰진다")
    void reconciliationFindsAndResolves() {
        String ok = createOrder(2, 1);
        confirm("a", ok, authenticate(ok, 59000), 59000);
        String drift = createOrder(3, 1);
        confirm("b", drift, authenticate(drift, 79000), 79000);
        rest.postForObject("/api/demo/orders/" + drift + "/pg-side-cancel", null, Map.class);

        Map<?, ?> run = rest.postForObject("/api/admin/reconciliations", null, Map.class);
        assertThat(run.get("matchedCount")).isEqualTo(1);
        assertThat(run.get("mismatchCount")).isEqualTo(1);

        List<?> items = rest.getForObject("/api/admin/reconciliations/" + run.get("id") + "/items", List.class);
        Map<?, ?> item = (Map<?, ?>) items.get(0);
        assertThat(item.get("orderNumber")).isEqualTo(drift);
        assertThat(item.get("mismatchType")).isEqualTo("STATUS_MISMATCH");

        rest.postForObject("/api/admin/reconciliations/items/" + item.get("id") + "/resolve", null, Map.class);
        assertThat(payment(drift).get("status")).isEqualTo("CANCELED");

        Map<?, ?> rerun = rest.postForObject("/api/admin/reconciliations", null, Map.class);
        assertThat(rerun.get("mismatchCount")).isEqualTo(0);
    }

    private int webhook(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.postForEntity("/api/webhooks/toss", new HttpEntity<>(body, headers), Void.class).getStatusCode().value();
    }
}
