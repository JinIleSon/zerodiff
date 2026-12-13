package com.zerodiff.demo;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class DemoScenarioStore {

    private final JdbcTemplate jdbc;

    public void set(String orderNumber, DemoScenario scenario) {
        jdbc.update("""
                INSERT INTO demo_scenario (order_number, scenario) VALUES (?, ?)
                ON CONFLICT (order_number) DO UPDATE SET scenario = EXCLUDED.scenario, consumed = FALSE
                """, orderNumber, scenario.name());
    }

    /** 아직 쓰지 않은 시나리오를 꺼내면서 사용 처리한다. 동시에 꺼내도 한 번만 적용된다. */
    public Optional<DemoScenario> consume(String orderNumber) {
        List<String> rows = jdbc.queryForList("""
                UPDATE demo_scenario SET consumed = TRUE
                 WHERE order_number = ? AND consumed = FALSE
                RETURNING scenario
                """, String.class, orderNumber);
        return rows.stream().findFirst().map(DemoScenario::valueOf).filter(s -> s != DemoScenario.NONE);
    }

    public Optional<DemoScenario> find(String orderNumber) {
        return jdbc.queryForList("SELECT scenario FROM demo_scenario WHERE order_number = ?", String.class, orderNumber)
                .stream().findFirst().map(DemoScenario::valueOf);
    }
}
