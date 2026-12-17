package com.ems.service.impl;

import com.ems.entity.SystemLog;
import com.ems.repository.SystemLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SystemLogSecurityAuditTest {

    @Mock
    private SystemLogRepository systemLogRepository;

    @InjectMocks
    private SystemLogServiceImpl systemLogService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void persistsAuthenticatedActorAndBeforeAfterStateForSecurityAudit() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        "security-admin@example.test",
                        "not-used",
                        List.of(
                                new SimpleGrantedAuthority("ROLE_ADMIN"),
                                new SimpleGrantedAuthority("access.manage"))));

        systemLogService.saveSecurityAuditLog(
                "spoofed-actor",
                "ROLE_EMPLOYEE",
                "UPDATE ACCESS ROLE",
                "Updated role CUSTOM_HR; bundles before=[HR_READ]; after=[HR_READ, PAYROLL_READ]");

        ArgumentCaptor<SystemLog> captor = ArgumentCaptor.forClass(SystemLog.class);
        verify(systemLogRepository).save(captor.capture());

        SystemLog saved = captor.getValue();
        assertEquals("security-admin@example.test", saved.getUsername());
        assertEquals("ADMIN", saved.getRole());
        assertEquals("UPDATE ACCESS ROLE", saved.getAction());
        org.junit.jupiter.api.Assertions.assertTrue(
                saved.getDescription().contains("bundles before=[HR_READ]"));
        org.junit.jupiter.api.Assertions.assertTrue(
                saved.getDescription().contains("after=[HR_READ, PAYROLL_READ]"));
    }

    @Test
    void propagatesAuditPersistenceFailureSoCallerCanRollBackSecurityMutation() {
        doThrow(new DataIntegrityViolationException("audit table unavailable"))
                .when(systemLogRepository).save(any(SystemLog.class));

        assertThrows(DataIntegrityViolationException.class,
                () -> systemLogService.saveSecurityAuditLog(
                        null, null, "ASSIGN ACCESS ROLES",
                        "Changed access roles for target user"));
    }
}
