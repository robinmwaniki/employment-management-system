package com.ems.department.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.department.dto.request.DepartmentRequest;
import com.ems.department.service.DepartmentService;
import com.ems.exception.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies department permissions are enforced when the domain service is
 * invoked directly, independently of DepartmentController.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DepartmentServiceMethodSecurityIntegrationTest {

    @Autowired
    private DepartmentService departmentService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void departmentReadsRequireDepartmentReadAtServiceBoundary() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> departmentService.getAllDepartments());

        authenticate("department-reader", "department.read");
        assertThat(departmentService.getAllDepartments()).isNotNull();

        authenticate("employee-reader", "employee.read");
        assertThrows(AccessDeniedException.class,
                () -> departmentService.getAllDepartments());
    }

    @Test
    @Transactional
    void departmentMutationsRequireTheirSpecificPermissionsAtServiceBoundary() {
        DepartmentRequest request = request();
        authenticate("department-reader", "department.read");
        assertThrows(AccessDeniedException.class,
                () -> departmentService.createDepartment(request));

        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> departmentService.createDepartment(request));

        authenticate("department-creator", "department.create");
        var created = departmentService.createDepartment(request);
        assertThat(created.getCode()).isEqualTo(request.getCode());

        authenticate("department-updater", "department.update");
        assertThrows(ResourceNotFoundException.class,
                () -> departmentService.updateDepartment(Long.MAX_VALUE, request));
        assertThrows(ResourceNotFoundException.class,
                () -> departmentService.updateDepartment(UUID.randomUUID(), request));

        authenticate("department-deleter", "department.delete");
        assertThrows(ResourceNotFoundException.class,
                () -> departmentService.deleteDepartment(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> departmentService.deleteDepartment(UUID.randomUUID()));

        authenticate("employee-reader", "employee.read");
        assertThrows(AccessDeniedException.class,
                () -> departmentService.deleteDepartment(Long.MAX_VALUE));
    }

    private DepartmentRequest request() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        DepartmentRequest request = new DepartmentRequest();
        request.setName("Service security department " + suffix);
        request.setCode("SSD" + suffix.toUpperCase());
        return request;
    }

    private void authenticate(String username, String permission) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username,
                        "not-used",
                        List.of(
                                new SimpleGrantedAuthority("ROLE_EMPLOYEE"),
                                new SimpleGrantedAuthority(permission))));
    }
}
