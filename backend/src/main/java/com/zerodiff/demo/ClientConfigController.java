package com.zerodiff.demo;

import com.zerodiff.pg.PgProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 프론트가 결제위젯을 띄울 때 필요한 공개 설정. 클라이언트 키는 공개돼도 되는 값이다. */
@RestController
@RequiredArgsConstructor
public class ClientConfigController {

    private final PgProperties pgProperties;

    @GetMapping("/api/config")
    public Map<String, Object> config() {
        return Map.of(
                "pgMode", pgProperties.mode(),
                "tossClientKey", pgProperties.clientKey() == null ? "" : pgProperties.clientKey(),
                // 토스 모드에서는 결제창 없이 체험하는 모의 PG도 함께 쓸 수 있다.
                "simulatorAvailable", "toss".equals(pgProperties.mode())
        );
    }
}
