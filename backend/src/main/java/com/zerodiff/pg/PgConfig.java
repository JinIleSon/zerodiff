package com.zerodiff.pg;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zerodiff.demo.ChaosPgClient;
import com.zerodiff.demo.DemoScenarioStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.Optional;

@Slf4j
@Configuration
public class PgConfig {

    @Bean
    @ConditionalOnProperty(name = "zerodiff.pg.mode", havingValue = "fake")
    public FakePgClient fakePgClient() {
        log.warn("가짜 PG(FakePgClient)로 동작합니다. 실제 토스페이먼츠 API를 호출하지 않습니다.");
        return new FakePgClient();
    }

    @Bean
    @ConditionalOnProperty(name = "zerodiff.pg.mode", havingValue = "toss", matchIfMissing = true)
    public TossPgClient tossPgClient(PgProperties props, ObjectMapper objectMapper) {
        if (props.secretKey() == null || props.secretKey().isBlank()) {
            throw new IllegalStateException("zerodiff.pg.secret-key(TOSS_SECRET_KEY)가 필요합니다.");
        }
        return new TossPgClient(props, objectMapper);
    }

    /** 애플리케이션 코드가 주입받는 PgClient. 시연용 장애 주입 계층을 한 겹 씌운다. */
    @Bean
    @Primary
    public PgClient pgClient(Optional<FakePgClient> fake, Optional<TossPgClient> toss, DemoScenarioStore scenarios) {
        PgClient base = fake.<PgClient>map(f -> f).or(() -> toss.map(t -> t)).orElseThrow();
        return new ChaosPgClient(base, scenarios);
    }
}
