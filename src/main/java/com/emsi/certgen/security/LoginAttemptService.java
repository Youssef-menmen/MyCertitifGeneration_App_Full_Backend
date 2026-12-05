package com.emsi.certgen.security;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

/** Limite les tentatives de connexion : 5 échecs par identifiant => blocage de 15 minutes. */
@Service
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final long BLOCK_SECONDS = 15 * 60;

    private record Attempt(int failures, Instant firstFailure) {}

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    private static String key(String identifier) {
        return identifier == null ? "" : identifier.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isBlocked(String identifier) {
        Attempt a = attempts.get(key(identifier));
        if (a == null) {
            return false;
        }
        if (Instant.now().isAfter(a.firstFailure().plusSeconds(BLOCK_SECONDS))) {
            attempts.remove(key(identifier));
            return false;
        }
        return a.failures() >= MAX_FAILURES;
    }

    public void recordFailure(String identifier) {
        attempts.compute(key(identifier), (k, a) -> {
            if (a == null || Instant.now().isAfter(a.firstFailure().plusSeconds(BLOCK_SECONDS))) {
                return new Attempt(1, Instant.now());
            }
            return new Attempt(a.failures() + 1, a.firstFailure());
        });
    }

    public void recordSuccess(String identifier) {
        attempts.remove(key(identifier));
    }
}
