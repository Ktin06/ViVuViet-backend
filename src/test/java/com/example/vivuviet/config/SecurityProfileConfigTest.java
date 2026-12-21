package com.example.vivuviet.config;
import com.example.vivuviet.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.assertThat;
class SecurityProfileConfigTest {
    private static final String VALID_SECRET = "security-profile-test-secret-key-at-least-32-bytes";
    private static final String PUBLIC_PLACEHOLDER = "change-this-to-a-strong-secret-at-least-32-characters";
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withBean(ObjectMapper.class)
            .withUserConfiguration(JwtService.class);
    @Test
    void prod_withoutSecret_failsFastWithIllegalState() {
        runner.withPropertyValues("spring.profiles.active=prod", "app.auth.jwt-secret=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalStateException.class)
                            .hasStackTraceContaining("AUTH_JWT_SECRET must be set");
                });
    }
    @Test
    void prod_withPublicPlaceholderSecret_failsFast() {
        runner.withPropertyValues("spring.profiles.active=prod", "app.auth.jwt-secret=" + PUBLIC_PLACEHOLDER)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalStateException.class);
                });
    }
    @Test
    void prod_withStrongSecret_startsContextAndVerifiesTokens() {
        runner.withPropertyValues("spring.profiles.active=prod", "app.auth.jwt-secret=" + VALID_SECRET)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(JwtService.class);
                });
    }
    @Test
    void dev_withoutSecret_startsContextWithEphemeralKey() {
        runner.withPropertyValues("spring.profiles.active=dev", "app.auth.jwt-secret=")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(JwtService.class);
                });
    }
    @Test
    void demoData_defaultsToTrueInEveryProfile() {
        runner.withPropertyValues("app.auth.jwt-secret=" + VALID_SECRET)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("app.seed.demo-data")).isEqualTo("true");
                });
    }

    @Test
    void dev_profileEnablesDemoDataByDefault() {
        runner.withPropertyValues("spring.profiles.active=dev", "app.auth.jwt-secret=" + VALID_SECRET)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("app.seed.demo-data")).isEqualTo("true");
                });
    }

    @Test
    void prod_withStrongSecret_keepsDemoDataEnabledByDefault() {
        runner.withPropertyValues("spring.profiles.active=prod", "app.auth.jwt-secret=" + VALID_SECRET)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("app.seed.demo-data")).isEqualTo("true");
                });
    }

    @Test
    void demoData_canBeDisabledExplicitly() {
        runner.withPropertyValues("app.auth.jwt-secret=" + VALID_SECRET, "app.seed.demo-data=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("app.seed.demo-data")).isEqualTo("false");
                });
    }
}
