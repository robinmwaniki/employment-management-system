package com.ems;

import com.ems.security.service.LoginAttemptService;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.security.max-login-attempts=5",
        "app.security.max-client-login-attempts=20",
        "app.security.lockout-minutes=15",
        "app.security.login-attempt-window-minutes=15",
        "jwt.secret=integration-test-secret-never-used-outside-test-context"
})
@Import(TestcontainersConfiguration.class)
class LoginAttemptServicePostgresIntegrationTests {

    @Autowired
    private LoginAttemptService loginAttemptService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MeterRegistry meterRegistry;

    @Value("${jwt.secret}")
    private String hmacSecret;

    @AfterEach
    void clearLoginAttemptRows() {
        jdbcTemplate.update("DELETE FROM login_attempts");
    }

    @Test
    void concurrentFailuresAcrossServiceInstancesShareOneAtomicAccountCounter() throws Exception {
        LoginAttemptService secondInstance = new LoginAttemptService(
                jdbcTemplate, meterRegistry, 5, 20, 15, 15, hmacSecret);
        ExecutorService executor = Executors.newFixedThreadPool(8);
        List<Future<?>> writes = new ArrayList<>();

        try {
            for (int i = 0; i < 5; i++) {
                LoginAttemptService instance = i % 2 == 0
                        ? loginAttemptService : secondInstance;
                writes.add(executor.submit(() ->
                        instance.loginFailed("Shared.User@example.test", "192.0.2.10")));
            }
            for (Future<?> write : writes) {
                write.get();
            }

            assertThat(secondInstance.isAccountLocked(" shared.user@example.test ")).isTrue();
            assertThat(loginAttemptService.isAccountLocked("SHARED.USER@example.test")).isTrue();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void successfulLoginClearsAccountFailuresButDoesNotClearSharedClientHistory() {
        for (int i = 0; i < 5; i++) {
            loginAttemptService.loginFailed("reset-me@example.test", "192.0.2.11");
        }
        assertThat(loginAttemptService.isAccountLocked("reset-me@example.test")).isTrue();

        loginAttemptService.loginSucceeded("reset-me@example.test");

        assertThat(loginAttemptService.isAccountLocked("reset-me@example.test")).isFalse();
        assertThat(loginAttemptService.isClientLocked("192.0.2.11")).isFalse();
    }

    @Test
    void expiredRowsAreNoLongerLockedAndNextFailureStartsANewWindow() {
        for (int i = 0; i < 5; i++) {
            loginAttemptService.loginFailed("expiry@example.test", "192.0.2.12");
        }
        assertThat(loginAttemptService.isAccountLocked("expiry@example.test")).isTrue();

        jdbcTemplate.update("""
                UPDATE login_attempts
                SET expires_at = CURRENT_TIMESTAMP - INTERVAL '1 second',
                    locked_until = CURRENT_TIMESTAMP - INTERVAL '1 second'
                WHERE bucket_type = 'account'
                """);

        assertThat(loginAttemptService.isAccountLocked("expiry@example.test")).isFalse();
        loginAttemptService.loginFailed("expiry@example.test", "192.0.2.12");
        assertThat(loginAttemptService.isAccountLocked("expiry@example.test")).isFalse();
    }

    @Test
    void persistedIdentifiersAreHashedRatherThanStoredAsRawUsernamesOrAddresses() {
        String username = "private-identifier@example.test";
        String address = "198.51.100.77";
        loginAttemptService.loginFailed(username, address);

        List<String> storedValues = jdbcTemplate.queryForList(
                "SELECT bucket_hash FROM login_attempts", String.class);

        assertThat(storedValues).hasSize(2);
        assertThat(storedValues).allSatisfy(value -> {
            assertThat(value).hasSize(64);
            assertThat(value).doesNotContain(username).doesNotContain(address);
        });
    }
}
