package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.exception.BusinessConflictException;
import com.ems.repository.UserRepository;
import com.ems.identity.service.UserAdministrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Verifies concurrent administrator deactivation cannot remove the final
 * enabled administrator.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ConcurrentFinalAdministratorProtectionIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserAdministrationService userService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void concurrentDisableRequestsLeaveExactlyOneEnabledAdministrator() throws Exception {
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        List<Long> administratorIds = transactions.execute(status -> {
            long existingEnabledAdministrators = userRepository.findAll().stream()
                    .filter(user -> user.getRole() == Role.ROLE_ADMIN)
                    .filter(user -> Boolean.TRUE.equals(user.getEnabled()))
                    .count();
            assertThat(existingEnabledAdministrators)
                    .as("the isolated Testcontainers database must not contain pre-existing enabled administrators")
                    .isZero();

            String suffix = UUID.randomUUID().toString().replace("-", "");
            User first = userRepository.save(User.builder()
                    .username("concurrent-admin-one-" + suffix)
                    .password("integration-test-password-not-used")
                    .role(Role.ROLE_ADMIN)
                    .enabled(true)
                    .build());
            User second = userRepository.save(User.builder()
                    .username("concurrent-admin-two-" + suffix)
                    .password("integration-test-password-not-used")
                    .role(Role.ROLE_ADMIN)
                    .enabled(true)
                    .build());
            userRepository.flush();
            return List.of(first.getId(), second.getId());
        });

        assertThat(administratorIds).hasSize(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<Boolean>> attempts = administratorIds.stream()
                    .map(id -> executor.submit(() -> {
                        ready.countDown();
                        if (!start.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting to start concurrent admin updates");
                        }
                        try {
                            SecurityContextHolder.setContext(SecurityContextHolder.createEmptyContext());
                            SecurityContextHolder.getContext().setAuthentication(
                                    new UsernamePasswordAuthenticationToken(
                                            "concurrent-admin-test",
                                            "not-used",
                                            List.of(
                                                    new SimpleGrantedAuthority("ROLE_ADMIN"),
                                                    new SimpleGrantedAuthority("user.manage"))));
                            userService.disableUser(id);
                            return true;
                        } catch (BusinessConflictException expected) {
                            return false;
                        } finally {
                            SecurityContextHolder.clearContext();
                        }
                    }))
                    .toList();

            assertThat(ready.await(10, TimeUnit.SECONDS))
                    .as("both administrator updates should be ready before either starts")
                    .isTrue();
            start.countDown();

            List<Boolean> outcomes = attempts.stream()
                    .map(future -> {
                        try {
                            return future.get(30, TimeUnit.SECONDS);
                        } catch (Exception exception) {
                            throw new AssertionError("Concurrent administrator update failed unexpectedly", exception);
                        }
                    })
                    .toList();

            assertThat(outcomes).containsExactlyInAnyOrder(true, false);
            assertThat(userRepository.findAll().stream()
                    .filter(user -> administratorIds.contains(user.getId()))
                    .filter(user -> user.getRole() == Role.ROLE_ADMIN)
                    .filter(user -> Boolean.TRUE.equals(user.getEnabled())))
                    .hasSize(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
            transactions.executeWithoutResult(status -> userRepository.deleteAllById(administratorIds));
        }
    }
}
