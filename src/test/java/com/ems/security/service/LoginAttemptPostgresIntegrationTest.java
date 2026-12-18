package com.ems.security.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ems.TestcontainersConfiguration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LoginAttemptPostgresIntegrationTest {

    @Autowired
    private LoginAttemptService loginAttemptService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private LoginClientAddressResolver clientAddressResolver;

    @Autowired
    private ObjectProvider<MeterRegistry> meterRegistryProvider;

    @Value("${LOGIN_ATTEMPT_HASH_SECRET:${JWT_SECRET:ems-local-login-attempt-key}}")
    private String hashSecret;

    @BeforeEach
    void clearThrottleState() {
        jdbcTemplate.update("DELETE FROM login_attempts");
    }

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void accountLockoutIsSharedAndSuccessfulLoginClearsAccountState() {
        String username = "  Robin.Test+" + UUID.randomUUID() + "@example.test ";

        for (int attempt = 0; attempt < 5; attempt++) {
            loginAttemptService.loginFailed(username);
        }

        assertThat(loginAttemptService.isAccountLocked(username.trim().toLowerCase()))
                .isTrue();

        loginAttemptService.loginSucceeded(username);

        assertThat(loginAttemptService.isAccountLocked(username)).isFalse();
    }

    @Test
    void failedLoginCountersSurviveTheOuterAuthenticationTransactionRollback() {
        String username = "rollback-" + UUID.randomUUID() + "@example.test";
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> {
            for (int attempt = 0; attempt < 5; attempt++) {
                loginAttemptService.loginFailed(username);
            }
            status.setRollbackOnly();
        });

        assertThat(loginAttemptService.isAccountLocked(username)).isTrue();
    }

    @Test
    void concurrentFailuresAreCountedAtomicallyAcrossIndependentServiceInstances() throws Exception {
        String username = "concurrent-" + UUID.randomUUID() + "@example.test";
        LoginAttemptService secondInstance = new LoginAttemptService(
                jdbcTemplate, clientAddressResolver, meterRegistryProvider,
                5, 25, 15, 15, 15, hashSecret);
        ExecutorService executor = Executors.newFixedThreadPool(10);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int attempt = 0; attempt < 10; attempt++) {
                LoginAttemptService instance = attempt % 2 == 0 ? loginAttemptService : secondInstance;
                futures.add(executor.submit(() -> instance.loginFailed(username)));
            }
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(loginAttemptService.isAccountLocked(username)).isTrue();
    }

    @Test
    void clientLockoutIsSharedAcrossDifferentAccountNames() {
        String clientAddress = "198.51.100.42";
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(clientAddress);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        for (int attempt = 0; attempt < 25; attempt++) {
            loginAttemptService.loginFailed("unknown-" + attempt + "-" + UUID.randomUUID());
        }

        assertThat(loginAttemptService.isClientLocked()).isTrue();

        loginAttemptService.loginSucceeded("valid-user@example.test");
        assertThat(loginAttemptService.isClientLocked()).isTrue();
    }

    @Test
    void expiredLocksResetOnTheNextFailure() {
        String username = "expiry-" + UUID.randomUUID() + "@example.test";
        for (int attempt = 0; attempt < 5; attempt++) {
            loginAttemptService.loginFailed(username);
        }
        assertThat(loginAttemptService.isAccountLocked(username)).isTrue();

        jdbcTemplate.update("""
                UPDATE login_attempts
                SET locked_until = CURRENT_TIMESTAMP - INTERVAL '1 second'
                WHERE dimension = 'ACCOUNT'
                """);

        assertThat(loginAttemptService.isAccountLocked(username)).isFalse();
        loginAttemptService.loginFailed(username);
        assertThat(loginAttemptService.isAccountLocked(username)).isFalse();
    }

    @Test
    void persistedKeysAreHmacFingerprintsAndExpiredRowsAreCleaned() {
        String username = "privacy-" + UUID.randomUUID() + "@example.test";
        loginAttemptService.loginFailed(username);

        String accountKey = jdbcTemplate.queryForObject(
                "SELECT key_hash FROM login_attempts WHERE dimension = 'ACCOUNT'",
                String.class);
        assertThat(accountKey).matches("[0-9a-f]{64}");
        assertThat(accountKey).doesNotContain(username);

        jdbcTemplate.update("""
                UPDATE login_attempts
                SET expires_at = CURRENT_TIMESTAMP - INTERVAL '1 second'
                """);
        assertThat(loginAttemptService.isAccountLocked(username)).isFalse();
        loginAttemptService.loginFailed("next-user-" + UUID.randomUUID());

        Integer remaining = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM login_attempts", Integer.class);
        assertThat(remaining).isEqualTo(2);
    }
}
