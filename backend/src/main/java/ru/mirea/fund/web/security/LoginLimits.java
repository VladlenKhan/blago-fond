package ru.mirea.fund.web.security;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.mirea.fund.web.error.ApiException;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Component
public class LoginLimits {
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final int MAX_BUCKETS = 20_000;
    private final Map<String, Bucket> buckets = new HashMap<>();

    public synchronized void attempt(String email, String ip) {
        Instant now = Instant.now();
        if (buckets.size() >= MAX_BUCKETS) {
            cleanup();
        }
        String accountKey = accountKey(email);
        String addressKey = "ip:" + ip;
        Bucket address = buckets.get(addressKey);
        Bucket account = buckets.get(accountKey);
        if (blocked(address, now, 30) || blocked(account, now, 5) || buckets.size() >= MAX_BUCKETS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Слишком много попыток входа. Повторите позже.");
        }
        buckets.put(addressKey, increment(address, now));
        buckets.put(accountKey, increment(account, now));
    }

    public synchronized void successful(String email) {
        buckets.remove(accountKey(email));
    }

    @Scheduled(fixedDelay = 60_000)
    public synchronized void cleanup() {
        Instant now = Instant.now();
        buckets.values().removeIf(bucket -> !bucket.expiresAt().isAfter(now));
    }

    private String accountKey(String email) {
        return "account:" + email;
    }

    private boolean blocked(Bucket bucket, Instant now, int maximum) {
        return bucket != null && bucket.expiresAt().isAfter(now) && bucket.attempts() >= maximum;
    }

    private Bucket increment(Bucket bucket, Instant now) {
        if (bucket == null || !bucket.expiresAt().isAfter(now)) {
            return new Bucket(1, now.plus(WINDOW));
        }
        return new Bucket(bucket.attempts() + 1, bucket.expiresAt());
    }

    private record Bucket(int attempts, Instant expiresAt) {}
}
