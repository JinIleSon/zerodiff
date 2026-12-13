package com.zerodiff.demo;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.order.OrderRepository;
import com.zerodiff.pg.SimulatedPgClient;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 토스 결제창 없이 체험하기. 결제창 인증까지만 모의 PG가 대신하고,
 * 그 뒤 승인·복구·환불·대사는 실제 토스 결제와 똑같은 서버 코드를 탄다.
 */
@RestController
@RequestMapping("/api/demo/sim-pg")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "zerodiff.pg.mode", havingValue = "toss", matchIfMissing = true)
public class SimPgController {

    private final SimulatedPgClient simulatedPgClient;
    private final OrderRepository orderRepository;

    public record AuthenticateRequest(@NotBlank String orderId, @Positive long amount) {
    }

    @PostMapping("/authenticate")
    public Map<String, Object> authenticate(@Valid @RequestBody AuthenticateRequest request) {
        if (orderRepository.findByOrderNumber(request.orderId()).isEmpty()) {
            throw new ApiException(ErrorCode.ORDER_NOT_FOUND);
        }
        // 금액은 그대로 받는다: 위변조 시도 데모에서 승인 단계의 금액 검증이 막아야 하기 때문.
        String paymentKey = simulatedPgClient.authenticate(request.orderId(), request.amount());
        return Map.of("paymentKey", paymentKey, "orderId", request.orderId(), "amount", request.amount());
    }
}
