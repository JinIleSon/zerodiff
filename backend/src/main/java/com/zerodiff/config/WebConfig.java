package com.zerodiff.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 프론트(Vercel)와 백엔드(Render)를 다른 도메인에 배포하므로 허용 출처를 환경변수로 받는다.
 * 환경변수에 오타가 있어도 데모가 막히지 않도록 Vercel 배포 도메인 패턴은 항상 허용한다.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    static final String VERCEL_ORIGIN_PATTERN = "https://zerodiff*.vercel.app";

    private final String[] allowedOrigins;

    public WebConfig(@Value("${zerodiff.cors.allowed-origins:http://localhost:5173}") String allowedOrigins) {
        Set<String> origins = new LinkedHashSet<>();
        Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .map(o -> o.endsWith("/") ? o.substring(0, o.length() - 1) : o)
                .filter(o -> !o.isEmpty())
                .forEach(origins::add);
        origins.add(VERCEL_ORIGIN_PATTERN);
        this.allowedOrigins = origins.toArray(String[]::new);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Idempotent-Replayed");
    }
}
