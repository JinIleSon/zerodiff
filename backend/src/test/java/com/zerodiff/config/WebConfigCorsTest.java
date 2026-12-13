package com.zerodiff.config;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WebConfigCorsTest {

    static class ExposedRegistry extends CorsRegistry {
        CorsConfiguration api() {
            Map<String, CorsConfiguration> configs = getCorsConfigurations();
            return configs.get("/api/**");
        }
    }

    private CorsConfiguration configFor(String envValue) {
        ExposedRegistry registry = new ExposedRegistry();
        new WebConfig(envValue).addCorsMappings(registry);
        return registry.api();
    }

    @Test
    void Vercel_배포_도메인은_환경변수에_오타가_있어도_허용한다() {
        CorsConfiguration config = configFor("https://zeroddiff.vercel.app");

        assertThat(config.checkOrigin("https://zerodiff-rosy.vercel.app")).isNotNull();
        assertThat(config.checkOrigin("https://zerodiff-git-main-son-014d.vercel.app")).isNotNull();
    }

    @Test
    void 환경변수의_출처는_끝_슬래시와_공백을_정리해서_허용한다() {
        CorsConfiguration config = configFor(" http://localhost:5173/ , https://shop.example.com ");

        assertThat(config.checkOrigin("http://localhost:5173")).isNotNull();
        assertThat(config.checkOrigin("https://shop.example.com")).isNotNull();
    }

    @Test
    void 목록에_없는_출처는_막는다() {
        CorsConfiguration config = configFor("http://localhost:5173");

        assertThat(config.checkOrigin("https://evil.example.com")).isNull();
        assertThat(config.checkOrigin("https://other.vercel.app")).isNull();
    }
}
