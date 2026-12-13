package com.zerodiff.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Neon·Render가 주는 "postgresql://user:pass@host/db?sslmode=require" 형식의 DATABASE_URL을
 * JDBC 형식과 사용자명·비밀번호로 나눠 준다. 배포할 때 연결 문자열을 그대로 붙여 넣으면 된다.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String raw = normalize(environment.getProperty("DATABASE_URL"));
        if (raw == null || !(raw.startsWith("postgres://") || raw.startsWith("postgresql://"))) {
            return;
        }
        URI uri = URI.create(raw.replaceFirst("^postgres(ql)?://", "http://"));
        Map<String, Object> props = new HashMap<>();
        String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        props.put("spring.datasource.url", "jdbc:postgresql://" + uri.getHost() + port + uri.getRawPath() + query);
        if (uri.getRawUserInfo() != null) {
            String[] parts = uri.getRawUserInfo().split(":", 2);
            props.put("spring.datasource.username", URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
            if (parts.length > 1) {
                props.put("spring.datasource.password", URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        environment.getPropertySources().addFirst(new MapPropertySource("databaseUrl", props));
    }

    /**
     * Neon 화면에서 복사할 때 딸려 오는 "psql '...'" 접두어, 따옴표, 공백을 걷어 낸다.
     */
    static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        if (v.startsWith("DATABASE_URL=")) {
            v = v.substring("DATABASE_URL=".length()).trim();
        }
        if (v.startsWith("psql ")) {
            v = v.substring(5).trim();
        }
        if (v.length() >= 2 && (v.startsWith("'") || v.startsWith("\"")) && v.charAt(v.length() - 1) == v.charAt(0)) {
            v = v.substring(1, v.length() - 1).trim();
        }
        // jdbc:postgresql://user:pass@host 처럼 사용자 정보가 붙은 JDBC 주소도 같은 방식으로 나눈다.
        if (v.startsWith("jdbc:postgresql://") && v.contains("@")) {
            v = v.substring("jdbc:".length());
        }
        return v;
    }
}
