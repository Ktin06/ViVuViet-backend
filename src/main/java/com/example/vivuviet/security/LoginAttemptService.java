package com.example.vivuviet.security;

import com.example.vivuviet.exception.ApplicationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * F-14 (F-MISS-04): in-memory brute-force throttle for POST /auth/login.
 * Key = lowercase(identifier) + "|" + client IP.
 * After {@code app.auth.login.max-failed} failures inside {@code app.auth.login.lock-minutes}
 * minutes the key is locked for the same duration; a successful login resets the counter.
 */
@Service
public class LoginAttemptService {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Map<String, Window> attempts = new ConcurrentHashMap<>();
    private final AtomicLong operations = new AtomicLong();
    private final Clock clock;
    private final int maxFailedAttempts;
    private final Duration window;

    @Autowired
    public LoginAttemptService(
            @Value("${app.auth.login.max-failed:5}") int maxFailedAttempts,
            @Value("${app.auth.login.lock-minutes:15}") int lockMinutes) {
        this(Clock.systemUTC(), maxFailedAttempts, lockMinutes);
    }

    public LoginAttemptService(Clock clock, int maxFailedAttempts, int lockMinutes) {
        if (maxFailedAttempts <= 0 || lockMinutes <= 0) {
            throw new IllegalArgumentException("Login throttle thresholds must be positive");
        }
        this.clock = clock;
        this.maxFailedAttempts = maxFailedAttempts;
        this.window = Duration.ofMinutes(lockMinutes);
    }

    public static String key(String identifier, String clientIp) {
        String normalizedIdentifier = identifier == null ? "" : identifier.trim().toLowerCase(Locale.ROOT);
        String normalizedIp = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim();
        return normalizedIdentifier + "|" + normalizedIp;
    }

    public void checkAllowed(String key) {
        Window window = attempts.get(key);
        if (window == null) {
            return;
        }
        Instant now = clock.instant();
        if (window.isLockedAt(now)) {
            throw ApplicationException.tooManyRequests(
                    "Đăng nhập sai quá nhiều lần, vui lòng thử lại sau " + remainingMinutes(window.lockedUntil, now) + " phút");
        }
        if (window.isStaleAt(now, this.window)) {
            attempts.remove(key, window);
        }
    }

    public void recordFailure(String key) {
        Instant now = clock.instant();
        attempts.compute(key, (k, existing) -> {
            if (existing == null || existing.isStaleAt(now, window) || existing.isLockedAt(now)) {
                return new Window(1, now, null);
            }
            int count = existing.count + 1;
            Instant lockedUntil = count >= maxFailedAttempts ? now.plus(window) : null;
            return new Window(count, existing.windowStart, lockedUntil);
        });
        if (attempts.size() > CLEANUP_THRESHOLD || operations.incrementAndGet() % 1000 == 0) {
            evictStale(now);
        }
    }

    public void reset(String key) {
        attempts.remove(key);
    }

    public boolean isLocked(String key) {
        Window window = attempts.get(key);
        return window != null && window.isLockedAt(clock.instant());
    }

    public int failureCount(String key) {
        Window window = attempts.get(key);
        return window == null ? 0 : window.count;
    }

    public void clearAll() {
        attempts.clear();
    }

    public int entryCount() {
        return attempts.size();
    }

    private void evictStale(Instant now) {
        for (Map.Entry<String, Window> entry : attempts.entrySet()) {
            Window window = entry.getValue();
            if (window.isStaleAt(now, this.window)) {
                attempts.remove(entry.getKey(), window);
            }
        }
    }

    private static long remainingMinutes(Instant lockedUntil, Instant now) {
        long seconds = Math.max(1, Duration.between(now, lockedUntil).toSeconds());
        return (seconds + 59) / 60;
    }

    private record Window(int count, Instant windowStart, Instant lockedUntil) {

        boolean isLockedAt(Instant now) {
            return lockedUntil != null && lockedUntil.isAfter(now);
        }

        boolean isStaleAt(Instant now, Duration duration) {
            if (isLockedAt(now)) {
                return false;
            }
            if (lockedUntil != null) {
                return !lockedUntil.isAfter(now);
            }
            return windowStart.plus(duration).isBefore(now);
        }
    }
}
