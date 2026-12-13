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
        if (raw == null) {
            return;
        }
        if (raw.startsWith("jdbc:")) {
            environment.getPropertySources().addFirst(
                    new MapPropertySource("databaseUrl", Map.of("spring.datasource.url", raw)));
            System.out.println("[zerodiff] DATABASE_URL: JDBC 형식 그대로 사용");
            return;
        }
        if (!(raw.startsWith("postgres://") || raw.startsWith("postgresql://"))) {
            if (raw.isEmpty() || !raw.startsWith("jdbc:")) {
                throw new IllegalStateException("[zerodiff] DATABASE_URL에서 postgres 주소를 찾지 못했어요 (값 길이 "
                        + raw.length() + "자). Neon의 Connection string(postgresql://...)을 그대로 넣어 주세요.");
            }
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
        System.out.println("[zerodiff] DATABASE_URL: postgresql:// 형식을 JDBC로 변환 (host=" + uri.getHost() + ")");
    }

    private static final java.util.regex.Pattern URL_IN_TEXT =
            java.util.regex.Pattern.compile("(jdbc:)?postgres(ql)?://[^\\s'\"\\u200B\\uFEFF]+");

    /**
     * 붙여 넣은 값 어디에 있든 postgres 주소 부분만 골라낸다.
     * Neon 화면의 "psql '...'" 접두어, 따옴표, "DATABASE_URL=" 같은 키 이름, 보이지 않는 문자도 무시한다.
     * jdbc:postgresql://user:pass@host 처럼 사용자 정보가 붙은 JDBC 주소는 같은 방식으로 나누고,
     * 사용자 정보가 없는 jdbc 주소는 그대로 둔다.
     */
    static String normalize(String value) {
        if (value == null) {
            return null;
        }
        java.util.regex.Matcher m = URL_IN_TEXT.matcher(value);
        if (!m.find()) {
            return value.trim();
        }
        String v = m.group();
        if (v.startsWith("jdbc:") && v.contains("@")) {
            v = v.substring("jdbc:".length());
        }
        return v;
    }
}
