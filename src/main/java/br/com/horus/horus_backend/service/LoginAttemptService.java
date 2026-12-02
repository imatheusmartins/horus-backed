package br.com.horus.horus_backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bloqueio temporario de login apos tentativas consecutivas sem sucesso (protecao contra forca bruta).
 * Implementacao em memoria: suficiente para uma unica instancia; com replicas, migrar para Redis/banco.
 */
@Service
public class LoginAttemptService {

    private final int maxAttempts;
    private final Duration lockDuration;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService(
            @Value("${app.security.login.max-attempts:5}") int maxAttempts,
            @Value("${app.security.login.lock-minutes:15}") long lockMinutes) {
        this.maxAttempts = maxAttempts;
        this.lockDuration = Duration.ofMinutes(lockMinutes);
    }

    public boolean isBlocked(String key) {
        Attempt attempt = attempts.get(key);
        if (attempt == null || attempt.lockedUntil == null) {
            return false;
        }
        if (Instant.now().isAfter(attempt.lockedUntil)) {
            attempts.remove(key);
            return false;
        }
        return true;
    }

    public void registerFailure(String key) {
        attempts.compute(key, (k, current) -> {
            Attempt attempt = current != null ? current : new Attempt();
            attempt.failures++;
            if (attempt.failures >= maxAttempts) {
                attempt.lockedUntil = Instant.now().plus(lockDuration);
            }
            return attempt;
        });
    }

    public void registerSuccess(String key) {
        attempts.remove(key);
    }

    private static final class Attempt {
        private int failures;
        private Instant lockedUntil;
    }
}
