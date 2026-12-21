package com.example.vivuviet.unit;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.example.vivuviet.exception.ApplicationCode;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.security.LoginAttemptService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BE-P10 — F-14 (F-MISS-04) login throttle, unit test với Clock điều khiển được (06-ke-hoach-test.md §3.10).
 * Key = lowercase(identifier) + "|" + IP; 5 lần sai trong 15 phút → khóa 15 phút → 429; reset khi đúng;
 * các key khác (user khác / IP khác) không ảnh hưởng; log không chứa mật khẩu hay identifier đầy đủ.
 */
class LoginAttemptServiceTest {

    private static final Instant T0 = Instant.parse("2026-12-21T10:00:00Z");
    private static final String IP = "10.0.0.1";

    private MutableClock clock;
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(T0);
        service = new LoginAttemptService(clock, 5, 15);
    }

    @AfterEach
    void tearDown() {
    }

    private String key(String identifier, String ip) {
        return LoginAttemptService.key(identifier, ip);
    }

    private void failTimes(String key, int times) {
        for (int i = 0; i < times; i++) {
            service.checkAllowed(key);
            service.recordFailure(key);
        }
    }

    private void assertLocked(String key) {
        assertThatThrownBy(() -> service.checkAllowed(key))
                .isInstanceOf(ApplicationException.class)
                .satisfies(ex -> {
                    ApplicationException app = (ApplicationException) ex;
                    assertThat(app.getApplicationCode()).isEqualTo(ApplicationCode.TOO_MANY_REQUESTS);
                    assertThat(app.getHttpStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                });
    }

    @Test
    void case01_fiveWrongAttempts_lockSixthCorrectRequestWith429() {
        String key = key("a@test.vn", IP);

        failTimes(key, 5);
        assertThat(service.isLocked(key)).isTrue();

        // 6th call (even with a correct password — throttle is checked before authentication)
        assertLocked(key);
        assertThat(service.failureCount(key)).isEqualTo(5);
    }

    @Test
    void case02_fourWrongThenSuccess_resetsCounterAndAllowsFurtherLogins() {
        String key = key("a@test.vn", IP);

        failTimes(key, 4);
        assertThat(service.isLocked(key)).isFalse();

        service.reset(key);

        assertThat(service.failureCount(key)).isZero();
        assertThat(service.isLocked(key)).isFalse();
        assertThatCode(() -> service.checkAllowed(key)).doesNotThrowAnyException();
        // And the next correct login (no failure recorded) stays allowed with 0 count
        assertThat(service.failureCount(key)).isZero();
        assertThat(service.entryCount()).isZero();
    }

    @Test
    void case03_lockExpiresAfter15Minutes_clockAllowsCorrectLoginAgain() {
        String key = key("a@test.vn", IP);
        failTimes(key, 5);
        assertLocked(key);

        // 14 minutes 59 seconds later: still locked
        clock.advance(Duration.ofMinutes(14).plusSeconds(59));
        assertLocked(key);

        // 15 minutes after lock: allowed again
        clock.set(T0.plus(Duration.ofMinutes(15)));
        assertThat(service.isLocked(key)).isFalse();
        assertThatCode(() -> service.checkAllowed(key)).doesNotThrowAnyException();
        assertThat(service.failureCount(key)).isZero();
    }

    @Test
    void case04_keyByIdentifier_userBBeforeAfterUserALocked_isNotAffected() {
        String keyA = key("a@test.vn", IP);
        String keyB = key("b@test.vn", IP);

        failTimes(keyA, 5);
        assertLocked(keyA);

        assertThat(service.isLocked(keyB)).isFalse();
        assertThatCode(() -> service.checkAllowed(keyB)).doesNotThrowAnyException();
        service.recordFailure(keyB);
        assertThat(service.failureCount(keyB)).isEqualTo(1);
        assertThat(service.failureCount(keyA)).isEqualTo(5);
    }

    @Test
    void case05_keyByIp_differentIpIsNotAffected() {
        String keyIp1 = key("a@test.vn", "10.0.0.1");
        String keyIp2 = key("a@test.vn", "10.0.0.2");

        failTimes(keyIp1, 5);
        assertLocked(keyIp1);

        assertThat(service.isLocked(keyIp2)).isFalse();
        assertThatCode(() -> service.checkAllowed(keyIp2)).doesNotThrowAnyException();
        failTimes(keyIp2, 4);
        assertThat(service.isLocked(keyIp2)).isFalse();
    }

    @Test
    void case06_keyNormalization_lowercasesIdentifierAndHandlesMissingIp() {
        String upper = LoginAttemptService.key("  A@Test.VN ", IP);
        String lower = LoginAttemptService.key("a@test.vn", IP);
        assertThat(upper).isEqualTo(lower).isEqualTo("a@test.vn|10.0.0.1");

        failTimes(upper, 5);
        assertLocked(lower);

        String noIp = LoginAttemptService.key("a@test.vn", null);
        assertThat(noIp).isEqualTo("a@test.vn|unknown");
        assertThat(service.isLocked(noIp)).isFalse();
        assertThat(LoginAttemptService.key("a@test.vn", "  ")).isEqualTo("a@test.vn|unknown");
    }

    @Test
    void case07_throttleDoesNotLogPasswordOrIdentifier() {
        Logger logger = (Logger) LoggerFactory.getLogger(LoginAttemptService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            String identifier = "secret.user@test.vn";
            String key = key(identifier, IP);
            String password = "SuperSecretP@ssw0rd";
            failTimes(key, 5);
            try {
                service.checkAllowed(key);
            } catch (ApplicationException ex) {
                assertThat(ex.getMessage()).doesNotContain(password).doesNotContain(identifier);
                assertThat(ex.getApplicationCode()).isEqualTo(ApplicationCode.TOO_MANY_REQUESTS);
            }
            assertThat(appender.list).allSatisfy(event -> {
                String msg = event.getFormattedMessage();
                assertThat(msg).doesNotContain(password).doesNotContain(identifier);
            });
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void case08_successfulLoginDoesNotIncrementCounter_andResetClearsOnlyOwnKey() {
        String keyA = key("a@test.vn", IP);
        String keyB = key("b@test.vn", IP);
        failTimes(keyA, 3);
        service.recordFailure(keyB);

        service.reset(keyA);

        assertThat(service.failureCount(keyA)).isZero();
        assertThat(service.failureCount(keyB)).isEqualTo(1);
        assertThat(service.isLocked(keyB)).isFalse();
    }

    @Test
    void failureWindowResetsAfter15MinutesEvenWithoutLock() {
        String key = key("a@test.vn", IP);
        failTimes(key, 4);
        assertThat(service.failureCount(key)).isEqualTo(4);

        clock.advance(Duration.ofMinutes(16));
        service.checkAllowed(key);
        assertThat(service.failureCount(key)).isZero();

        service.recordFailure(key);
        assertThat(service.failureCount(key)).isEqualTo(1);
    }

    @Test
    void lockMessage_mentionsRemainingMinutesAndDoesNotLeakKey() {
        String key = key("a@test.vn", IP);
        failTimes(key, 5);
        clock.advance(Duration.ofMinutes(5));

        assertThatThrownBy(() -> service.checkAllowed(key))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("10 phút")
                .hasMessageNotContaining("a@test.vn")
                .hasMessageNotContaining(IP);
    }

    @Test
    void staleEntries_areEvictedWhenManyKeysRecorded() {
        for (int i = 0; i < 50; i++) {
            service.recordFailure(key("user" + i + "@test.vn", "10.1.0." + (i % 250)));
        }
        int before = service.entryCount();
        assertThat(before).isEqualTo(50);

        clock.advance(Duration.ofMinutes(30));
        for (int i = 0; i < 1000; i++) {
            service.recordFailure(key("other" + i + "@test.vn", "10.2.0.1"));
        }
        // Cleanup runs every 1000 operations: stale windows from 30 minutes ago are removed
        assertThat(service.entryCount()).isLessThan(before + 1000);
    }

    @Test
    void constructor_rejectsNonPositiveConfiguration() {
        assertThatThrownBy(() -> new LoginAttemptService(clock, 0, 15))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginAttemptService(clock, 5, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        void set(Instant instant) {
            now = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
