package com.zerodiff.demo;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.order.Order;
import com.zerodiff.order.OrderService;
import com.zerodiff.order.OrderStatus;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/demo/orders/{orderNumber}/scenario")
@RequiredArgsConstructor
public class DemoController {

    private final DemoScenarioStore store;
    private final OrderService orderService;

    public record ScenarioRequest(@NotNull DemoScenario scenario) {
    }

    @PutMapping
    public Map<String, Object> set(@PathVariable String orderNumber, @RequestBody ScenarioRequest request) {
        Order order = orderService.get(orderNumber);
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "결제 전 주문에만 시나리오를 지정할 수 있습니다.");
        }
        store.set(orderNumber, request.scenario());
        return Map.of("orderNumber", orderNumber, "scenario", request.scenario());
    }

    @GetMapping
    public Map<String, Object> get(@PathVariable String orderNumber) {
        return Map.of("orderNumber", orderNumber,
                "scenario", store.find(orderNumber).orElse(DemoScenario.NONE));
    }
}
