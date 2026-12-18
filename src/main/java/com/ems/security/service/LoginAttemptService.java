package com.ems.security.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

/**
 * Shared PostgreSQL-backed login throttling. Only HMAC fingerprints of account
 * names and client addresses are persisted; raw identifiers are never stored.
 */
@Slf4j
@Service
public class LoginAttemptService {

    private static final String ACCOUNT = "ACCOUNT";
    private static final String CLIENT = "CLIENT";
    private static final String RESET_WINDOW = """
            (login_attempts.window_started_at <= CURRENT_TIMESTAMP - (? * INTERVAL '1 minute')
             OR (login_attempts.locked_until IS NOT NULL
                 AND login_attempts.locked_until <= CURRENT_TIMESTAMP))
            """;

    private static final String RECORD_FAILURE_SQL = """
            INSERT INTO login_attempts (
                dimension, key_hash, failure_count, window_started_at,
                locked_until, expires_at, updated_at
            )
            VALUES (?, ?, 1, CURRENT_TIMESTAMP, NULL,
                    CURRENT_TIMESTAMP + (? * INTERVAL '1 minute'), CURRENT_TIMESTAMP)
            ON CONFLICT (dimension, key_hash) DO UPDATE SET
                failure_count = CASE WHEN %1$s
                    THEN 1 ELSE login_attempts.failure_count + 1 END,
                window_started_at = CASE WHEN %2$s
                    THEN CURRENT_TIMESTAMP ELSE login_attempts.window_started_at END,
                locked_until = CASE
                    WHEN (CASE WHEN %3$s
                        THEN 1 ELSE login_attempts.failure_count + 1 END) >= ?
                    THEN CURRENT_TIMESTAMP + (? * INTERVAL '1 minute')
                    ELSE NULL
                END,
                expires_at = CURRENT_TIMESTAMP + (? * INTERVAL '1 minute'),
                updated_at = CURRENT_TIMESTAMP
            """.formatted(RESET_WINDOW, RESET_WINDOW, RESET_WINDOW);

    private static final String IS_LOCKED_SQL = """
            SELECT EXISTS (
                SELECT 1 FROM login_attempts
                WHERE dimension = ? AND key_hash = ?
                  AND locked_until IS NOT NULL
                  AND locked_until > CURRENT_TIMESTAMP
            )
            """;

    private final JdbcTemplate jdbcTemplate;
    private final LoginClientAddressResolver clientAddressResolver;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    private final int maxAccountAttempts;
    private final int maxClientAttempts;
    private final long windowMinutes;
    private final long accountLockoutMinutes;
    private final long clientLockoutMinutes;
    private final long retentionMinutes;
    private final byte[] hashSecret;

    public LoginAttemptService(
            JdbcTemplate jdbcTemplate,
            LoginClientAddressResolver clientAddressResolver,
            ObjectProvider<MeterRegistry> meterRegistryProvider,
            @Value("${app.security.max-login-attempts:5}") int maxAccountAttempts,
            @Value("${app.security.max-client-login-attempts:25}") int maxClientAttempts,
            @Value("${app.security.login-attempt-window-minutes:15}") long windowMinutes,
            @Value("${app.security.lockout-minutes:15}") long accountLockoutMinutes,
            @Value("${app.security.client-lockout-minutes:15}") long clientLockoutMinutes,
            @Value("${LOGIN_ATTEMPT_HASH_SECRET:${JWT_SECRET:ems-local-login-attempt-key}}") String hashSecret) {
        this.jdbcTemplate = jdbcTemplate;
        this.clientAddressResolver = clientAddressResolver;
        this.meterRegistryProvider = meterRegistryProvider;
        if (maxAccountAttempts < 1 || maxClientAttempts < 1
                || windowMinutes < 1 || accountLockoutMinutes < 1 || clientLockoutMinutes < 1) {
            throw new IllegalArgumentException("Login throttling limits and durations must be positive.");
        }
        this.maxAccountAttempts = maxAccountAttempts;
        this.maxClientAttempts = maxClientAttempts;
        this.windowMinutes = windowMinutes;
        this.accountLockoutMinutes = accountLockoutMinutes;
        this.clientLockoutMinutes = clientLockoutMinutes;
        this.retentionMinutes = Math.max(24 * 60L,
                windowMinutes + Math.max(accountLockoutMinutes, clientLockoutMinutes));
        this.hashSecret = hashSecret.getBytes(StandardCharsets.UTF_8);
    }

    public boolean isLocked(String username) {
        return isAccountLocked(username) || isClientLocked();
    }

    public boolean isAccountLocked(String username) {
        return isLocked(ACCOUNT, normalizeAccount(username));
    }

    public boolean isClientLocked() {
        return isLocked(CLIENT, clientAddressResolver.resolveCurrentClientAddress());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void loginFailed(String username) {
        try {
            // TTL cleanup bounds stale key retention even when the application
            // receives a long stream of unique, attacker-controlled identifiers.
            jdbcTemplate.update("DELETE FROM login_attempts WHERE expires_at <= CURRENT_TIMESTAMP");
            recordFailure(ACCOUNT, normalizeAccount(username),
                    maxAccountAttempts, accountLockoutMinutes);
            recordFailure(CLIENT, clientAddressResolver.resolveCurrentClientAddress(),
                    maxClientAttempts, clientLockoutMinutes);
            incrementMetric("ems.auth.login_attempts", "dimension", ACCOUNT);
            incrementMetric("ems.auth.login_attempts", "dimension", CLIENT);
        } catch (DataAccessException exception) {
            throw unavailable(exception);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void loginSucceeded(String username) {
        try {
            jdbcTemplate.update(
                    "DELETE FROM login_attempts WHERE (dimension = ? AND key_hash = ?) "
                            + "OR (dimension = ? AND key_hash = ?)",
                    ACCOUNT, fingerprint(ACCOUNT, normalizeAccount(username)),
                    CLIENT, fingerprint(CLIENT, clientAddressResolver.resolveCurrentClientAddress()));
        } catch (DataAccessException exception) {
            throw unavailable(exception);
        }
    }

    private boolean isLocked(String dimension, String identifier) {
        try {
            Boolean locked = jdbcTemplate.queryForObject(
                    IS_LOCKED_SQL, Boolean.class, dimension, fingerprint(dimension, identifier));
            boolean result = Boolean.TRUE.equals(locked);
            if (result) {
                incrementMetric("ems.auth.login_throttled", "dimension", dimension);
            }
            return result;
        } catch (DataAccessException exception) {
            // Fail closed: authentication must not continue without the shared
            // throttle store, otherwise a database outage disables this control.
            throw unavailable(exception);
        }
    }

    private void recordFailure(
            String dimension, String identifier, int maxAttempts, long lockoutMinutes) {
        jdbcTemplate.update(RECORD_FAILURE_SQL,
                dimension,
                fingerprint(dimension, identifier),
                retentionMinutes,
                windowMinutes,
                windowMinutes,
                windowMinutes,
                maxAttempts,
                lockoutMinutes,
                retentionMinutes);
    }

    private String normalizeAccount(String username) {
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        // Usernames are bounded at the key boundary even if a caller bypasses DTO validation.
        return normalized.length() <= 320 ? normalized : normalized.substring(0, 320);
    }

    private String fingerprint(String dimension, String identifier) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hashSecret, "HmacSHA256"));
            byte[] digest = mac.doFinal(
                    (dimension + ":" + identifier).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to fingerprint login throttle key.", exception);
        }
    }

    private void incrementMetric(String name, String tagName, String tagValue) {
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            Counter.builder(name).tag(tagName, tagValue).register(registry).increment();
        }
    }

    private AuthenticationServiceException unavailable(DataAccessException exception) {
        log.warn("Shared login-throttling store unavailable; denying authentication. cause={}",
                exception.getClass().getSimpleName());
        return new AuthenticationServiceException(
                "Authentication is temporarily unavailable.", exception);
    }
}
