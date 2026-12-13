package com.zerodiff.demo;

import com.zerodiff.pg.FakePgClient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * 가짜 PG 모드 전용. 토스 결제위젯 대신 "결제창 인증 완료" 상태를 만들어 준다.
 * 네트워크 없이 로컬에서 전체 흐름을 돌려볼 때 쓴다.
 */
@RestController
@RequestMapping("/api/dev/fake-pg")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "zerodiff.pg.mode", havingValue = "fake")
public class FakePgController {

    private final FakePgClient fakePgClient;

    public record AuthenticateRequest(@NotBlank String orderId, @Positive long amount) {
    }

    @PostMapping("/authenticate")
    public Map<String, Object> authenticate(@RequestBody AuthenticateRequest request) {
        String paymentKey = "fake_" + UUID.randomUUID().toString().replace("-", "");
        fakePgClient.authenticate(paymentKey, request.orderId(), request.amount());
        return Map.of("paymentKey", paymentKey, "orderId", request.orderId(), "amount", request.amount());
    }
}
