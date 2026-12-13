package com.zerodiff;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OrderListTest extends IntegrationTestSupport {

    @Test
    @DisplayName("고객 주문 목록은 상품 항목까지 담아 최신순으로 돌려준다")
    void listsOrdersWithItems() {
        String first = createOrder(1L, 1);
        String second = createOrder(2L, 2);

        ResponseEntity<List> response = rest.getForEntity("/api/orders?customerKey=tester", List.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> body = response.getBody();
        assertThat(body).extracting(o -> o.get("orderNumber")).containsExactly(second, first);
        assertThat((List<?>) body.get(0).get("items")).hasSize(1);
    }
}
