package com.zerodiff.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseUrlEnvironmentPostProcessorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "postgresql://neon_user:p%40ss@ep-x.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require",
            "postgres://neon_user:p%40ss@ep-x.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require",
            "psql 'postgresql://neon_user:p%40ss@ep-x.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require'",
            "  \"postgresql://neon_user:p%40ss@ep-x.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require\"\n",
            "DATABASE_URL=postgresql://neon_user:p%40ss@ep-x.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require",
            "jdbc:postgresql://neon_user:p%40ss@ep-x.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require",
            "\uFEFFpostgresql://neon_user:p%40ss@ep-x.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require\u200B"
    })
    void Neon_연결_문자열을_여러_형태로_붙여_넣어도_JDBC로_바꾼다(String value) {
        MockEnvironment env = new MockEnvironment().withProperty("DATABASE_URL", value);

        new DatabaseUrlEnvironmentPostProcessor().postProcessEnvironment(env, null);

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://ep-x.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("neon_user");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("p@ss");
    }

    @org.junit.jupiter.api.Test
    void 사용자_정보가_없는_JDBC_주소는_그대로_쓴다() {
        String jdbc = "jdbc:postgresql://ep-x.ap-southeast-1.aws.neon.tech/neondb?user=neon_user&password=pw&sslmode=require";
        MockEnvironment env = new MockEnvironment().withProperty("DATABASE_URL", " " + jdbc + "\n");

        new DatabaseUrlEnvironmentPostProcessor().postProcessEnvironment(env, null);

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo(jdbc);
    }
}
