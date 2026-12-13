package com.zerodiff.pg;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param mode toss(실제 토스페이먼츠 API) 또는 fake(메모리 PG, 테스트·오프라인 개발용)
 */
@ConfigurationProperties(prefix = "zerodiff.pg")
public record PgProperties(
        String mode,
        String baseUrl,
        String secretKey,
        String clientKey,
        Duration connectTimeout,
        Duration readTimeout
) {

    public PgProperties {
        if (mode == null) mode = "toss";
        if (baseUrl == null) baseUrl = "https://api.tosspayments.com";
        if (connectTimeout == null) connectTimeout = Duration.ofSeconds(3);
        if (readTimeout == null) readTimeout = Duration.ofSeconds(30);
    }
}
