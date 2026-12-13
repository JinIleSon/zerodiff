package com.zerodiff.pg;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class PgConfig {

    @Bean
    public PgClient pgClient(PgProperties props, ObjectMapper objectMapper) {
        if ("fake".equalsIgnoreCase(props.mode())) {
            log.warn("가짜 PG(FakePgClient)로 동작합니다. 실제 토스페이먼츠 API를 호출하지 않습니다.");
            return new FakePgClient();
        }
        if (props.secretKey() == null || props.secretKey().isBlank()) {
            throw new IllegalStateException("zerodiff.pg.secret-key(TOSS_SECRET_KEY)가 필요합니다.");
        }
        return new TossPgClient(props, objectMapper);
    }
}
