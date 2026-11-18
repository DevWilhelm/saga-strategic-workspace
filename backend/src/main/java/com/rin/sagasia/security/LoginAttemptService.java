package com.rin.sagasia.security;

import com.rin.sagasia.config.AppProperties;
import com.rin.sagasia.exception.TooManyLoginAttemptsException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts failed sign-ins per account identifier and per client IP, in memory.
 * Once either count reaches its limit inside the window, sign-in is refused until the window ends.
 * A successful sign-in clears the account's count. With more than one backend instance, each keeps
 * its own counts, so the effective limit is per instance.
 */
@Service
public class LoginAttemptService {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final AppProperties.Login settings;
    private final Clock clock;
    private final Map<String, Window> failures = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService(AppProperties appProperties) {
        this(appProperties, Clock.systemUTC());
    }

    LoginAttemptService(AppProperties appProperties, Clock clock) {
        this.settings = appProperties.getSecurity().getLogin();
        this.clock = clock;
    }

    /** Throws when this account or IP has used up its failed attempts. */
    public void checkAllowed(String identifier, String ip) {
        Instant now = clock.instant();
        Duration wait = longestWait(now,
                blockedFor(accountKey(identifier), settings.getMaxFailuresPerAccount(), now),
                blockedFor(ipKey(ip), settings.getMaxFailuresPerIp(), now));
        if (wait != null) {
            throw new TooManyLoginAttemptsException(Math.max(1, wait.toSeconds()));
        }
    }

    public void recordFailure(String identifier, String ip) {
        Instant now = clock.instant();
        if (failures.size() > CLEANUP_THRESHOLD) {
            failures.values().removeIf(w -> w.expired(now));
        }
        increment(accountKey(identifier), now);
        increment(ipKey(ip), now);
    }

    public void recordSuccess(String identifier) {
        failures.remove(accountKey(identifier));
    }

    private void increment(String key, Instant now) {
        if (key == null) {
            return;
        }
        Duration window = Duration.ofMinutes(settings.getWindowMinutes());
        failures.compute(key, (k, w) -> (w == null || w.expired(now)) ? new Window(now.plus(window), 1) : w.plusOne());
    }

    private Duration blockedFor(String key, int limit, Instant now) {
        if (key == null || limit <= 0) {
            return null;
        }
        Window w = failures.get(key);
        if (w == null || w.expired(now) || w.count() < limit) {
            return null;
        }
        return Duration.between(now, w.endsAt());
    }

    private static Duration longestWait(Instant now, Duration a, Duration b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.compareTo(b) >= 0 ? a : b;
    }

    private static String accountKey(String identifier) {
        return identifier == null || identifier.isBlank() ? null : "account:" + identifier.trim().toLowerCase(Locale.ROOT);
    }

    private static String ipKey(String ip) {
        return ip == null || ip.isBlank() ? null : "ip:" + ip;
    }

    private record Window(Instant endsAt, int count) {
        boolean expired(Instant now) {
            return !now.isBefore(endsAt);
        }

        Window plusOne() {
            return new Window(endsAt, count + 1);
        }
    }
}
