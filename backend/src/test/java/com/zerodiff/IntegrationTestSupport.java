package com.zerodiff;

import com.zerodiff.demo.DemoScenario;
import com.zerodiff.demo.DemoScenarioStore;
import com.zerodiff.order.OrderDtos;
import com.zerodiff.pg.FakePgClient;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 실제 PostgreSQL + 가짜 PG로 HTTP 요청을 보내는 통합 테스트 기반 클래스 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

    @Autowired
    protected TestRestTemplate rest;
    @Autowired
    protected FakePgClient fakePg;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected DemoScenarioStore scenarios;

    @BeforeEach
    void cleanUp() {
        jdbc.execute("""
                truncate reconciliation_item, reconciliation_run, webhook_event, payment_cancel,
                         payment_event, payment, idempotency_record, demo_scenario, order_item, orders
                restart identity cascade""");
        fakePg.reset();
    }

    protected String createOrder(long productId, int quantity) {
        var request = new OrderDtos.CreateOrderRequest("tester", List.of(new OrderDtos.Line(productId, quantity)));
        Map<?, ?> body = rest.postForObject("/api/orders", request, Map.class);
        return (String) body.get("orderNumber");
    }

    /** 결제창 인증까지 끝난 상태를 만든다. */
    protected String authenticate(String orderNumber, long amount) {
        String paymentKey = "fake_" + UUID.randomUUID().toString().replace("-", "");
        fakePg.authenticate(paymentKey, orderNumber, amount);
        return paymentKey;
    }

    protected void scenario(String orderNumber, DemoScenario scenario) {
        scenarios.set(orderNumber, scenario);
    }

    protected ResponseEntity<Map> confirm(String idempotencyKey, String orderNumber, String paymentKey, long amount) {
        return post("/api/payments/confirm", idempotencyKey,
                Map.of("paymentKey", paymentKey, "orderId", orderNumber, "amount", amount));
    }

    protected ResponseEntity<Map> cancel(String idempotencyKey, String orderNumber, Long amount) {
        Map<String, Object> body = amount == null ? Map.of("reason", "테스트") : Map.of("amount", amount, "reason", "테스트");
        return post("/api/payments/" + orderNumber + "/cancel", idempotencyKey, body);
    }

    protected Map<?, ?> payment(String orderNumber) {
        Map<?, ?> detail = rest.getForObject("/api/payments/" + orderNumber, Map.class);
        return (Map<?, ?>) detail.get("payment");
    }

    protected ResponseEntity<Map> post(String path, String idempotencyKey, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (idempotencyKey != null) {
            headers.set("Idempotency-Key", idempotencyKey);
        }
        return rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
    }
}
