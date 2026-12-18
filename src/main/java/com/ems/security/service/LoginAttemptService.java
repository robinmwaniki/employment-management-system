package com.ems.security.service;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class LoginAttemptService {
    private static final String ACCOUNT = "account";
    private static final String CLIENT = "client";
    private static final String UPSERT =
            "INSERT INTO login_attempts (bucket_type,bucket_hash,failure_count,window_started_at,locked_until,expires_at,updated_at) " +
            "VALUES (?, ?, 1, ?, NULL, ?, ?) " +
            "ON CONFLICT (bucket_type,bucket_hash) DO UPDATE SET " +
            "failure_count = CASE WHEN login_attempts.expires_at <= ? THEN 1 ELSE login_attempts.failure_count + 1 END, " +
            "window_started_at = CASE WHEN login_attempts.expires_at <= ? THEN ? ELSE login_attempts.window_started_at END, " +
            "locked_until = CASE WHEN (CASE WHEN login_attempts.expires_at <= ? THEN 1 ELSE login_attempts.failure_count + 1 END) >= ? " +
            "THEN ? + (? * INTERVAL '1 minute') ELSE NULL END, " +
            "expires_at = EXCLUDED.expires_at, updated_at = EXCLUDED.updated_at " +
            "RETURNING failure_count, locked_until";

    private final JdbcTemplate jdbcTemplate;
    private final MeterRegistry meterRegistry;
    private final int maxAccountAttempts;
    private final int maxClientAttempts;
    private final long lockoutMinutes;
    private final long windowMinutes;
    private final byte[] hmacKey;

    public LoginAttemptService(
            JdbcTemplate jdbcTemplate,
            MeterRegistry meterRegistry,
            @Value("${app.security.max-login-attempts:5}") int maxAccountAttempts,
            @Value("${app.security.max-client-login-attempts:20}") int maxClientAttempts,
            @Value("${app.security.lockout-minutes:15}") long lockoutMinutes,
            @Value("${app.security.login-attempt-window-minutes:15}") long windowMinutes,
            @Value("${jwt.secret}") String hmacSecret) {
        if (maxAccountAttempts < 1 || maxClientAttempts < 1 || lockoutMinutes < 1
                || windowMinutes < 1 || hmacSecret == null || hmacSecret.isBlank()) {
            throw new IllegalArgumentException("Login throttling configuration is invalid.");
        }
        this.jdbcTemplate = jdbcTemplate;
        this.meterRegistry = meterRegistry;
        this.maxAccountAttempts = maxAccountAttempts;
        this.maxClientAttempts = maxClientAttempts;
        this.lockoutMinutes = lockoutMinutes;
        this.windowMinutes = windowMinutes;
        this.hmacKey = hmacSecret.getBytes(StandardCharsets.UTF_8);
    }

    public boolean isAccountLocked(String username) {
        return isLocked(ACCOUNT, username);
    }

    public boolean isLocked(String username) {
        return isAccountLocked(username);
    }

    public boolean isClientLocked(String clientIdentifier) {
        return isLocked(CLIENT, clientIdentifier);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void loginFailed(String username, String clientIdentifier) {
        try {
            Instant now = Instant.now();
            purgeExpired(now);
            boolean accountLocked = recordFailure(ACCOUNT, username, maxAccountAttempts, now);
            boolean clientLocked = recordFailure(CLIENT, clientIdentifier, maxClientAttempts, now);
            meterRegistry.counter("ems.auth.login.failure", "scope", "account").increment();
            meterRegistry.counter("ems.auth.login.failure", "scope", "client").increment();
            if (accountLocked) {
                meterRegistry.counter("ems.auth.login.throttled", "scope", "account").increment();
            }
            if (clientLocked) {
                meterRegistry.counter("ems.auth.login.throttled", "scope", "client").increment();
            }
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void loginSucceeded(String username) {
        try {
            jdbcTemplate.update(
                    "DELETE FROM login_attempts WHERE bucket_type = ? AND bucket_hash = ?",
                    ACCOUNT, hash(ACCOUNT, normalize(username)));
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    private boolean isLocked(String type, String identifier) {
        try {
            purgeExpired(Instant.now());
            Boolean locked = jdbcTemplate.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM login_attempts " +
                    "WHERE bucket_type = ? AND bucket_hash = ? " +
                    "AND locked_until > CURRENT_TIMESTAMP AND expires_at > CURRENT_TIMESTAMP)",
                    Boolean.class, type, hash(type, normalize(identifier)));
            boolean result = Boolean.TRUE.equals(locked);
            if (result) {
                meterRegistry.counter("ems.auth.login.throttled", "scope", type).increment();
            }
            return result;
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    private void purgeExpired(Instant now) {
        jdbcTemplate.update("DELETE FROM login_attempts WHERE expires_at <= ?", Timestamp.from(now));
    }

    private boolean recordFailure(String type, String identifier, int threshold, Instant now) {
        Instant expiresAt = now.plus(Duration.ofMinutes(Math.max(windowMinutes, lockoutMinutes)));
        Timestamp timestamp = Timestamp.from(now);
        AttemptState state = jdbcTemplate.queryForObject(
                UPSERT,
                (rs, rowNum) -> new AttemptState(
                        rs.getInt("failure_count"),
                        rs.getTimestamp("locked_until") == null
                                ? null : rs.getTimestamp("locked_until").toInstant()),
                type, hash(type, normalize(identifier)), timestamp,
                Timestamp.from(expiresAt), timestamp,
                timestamp, timestamp, timestamp, timestamp, threshold, timestamp, lockoutMinutes);
        return state != null && state.lockedUntil() != null && state.lockedUntil().isAfter(now);
    }

    private String hash(String type, String normalizedIdentifier) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(
                    (type + ":" + normalizedIdentifier).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to protect login attempt identifier.", ex);
        }
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return normalized.length() > 256 ? normalized.substring(0, 256) : normalized;
    }

    private static ResponseStatusException unavailable(DataAccessException cause) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Authentication is temporarily unavailable.", cause);
    }

    private record AttemptState(int failures, Instant lockedUntil) { }
}