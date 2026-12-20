package com.ems.security.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationServiceException;

class LoginAttemptServiceFailureTest {

    private JdbcTemplate jdbcTemplate;
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        LoginClientAddressResolver addressResolver = mock(LoginClientAddressResolver.class);
        ObjectProvider<MeterRegistry> meterRegistryProvider = mock(ObjectProvider.class);
        when(addressResolver.resolveCurrentClientAddress()).thenReturn("198.51.100.20");
        service = new LoginAttemptService(
                jdbcTemplate, addressResolver, meterRegistryProvider,
                5, 25, 15, 15, 15, "unit-test-only-high-entropy-secret");
    }

    @Test
    void accountLockCheckFailsClosedWhenPostgresIsUnavailable() {
        when(jdbcTemplate.queryForObject(
                anyString(), eq(Boolean.class), eq("ACCOUNT"), anyString()))
                .thenThrow(new DataAccessResourceFailureException("database unavailable"));

        AuthenticationServiceException exception = assertThrows(
                AuthenticationServiceException.class,
                () -> service.isAccountLocked("employee@example.test"));

        assertThat(exception).hasMessage("Authentication is temporarily unavailable.");
    }

    @Test
    void successfulLoginResetFailsClosedWhenPostgresIsUnavailable() {
        org.mockito.Mockito.doThrow(new DataAccessResourceFailureException("database unavailable"))
                .when(jdbcTemplate).update(anyString(), any(Object.class), any(Object.class));

        AuthenticationServiceException exception = assertThrows(
                AuthenticationServiceException.class,
                () -> service.loginSucceeded("employee@example.test"));

        assertThat(exception).hasMessage("Authentication is temporarily unavailable.");
        verify(jdbcTemplate).update(anyString(), any(Object.class), any(Object.class));
    }
}
