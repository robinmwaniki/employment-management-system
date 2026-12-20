package com.ems.identity.unit;

import com.ems.dto.request.UserRequest;
import com.ems.entity.Employee;
import com.ems.entity.Role;
import com.ems.entity.User;
import com.ems.identity.service.UserAdministrationServiceImpl;
import com.ems.exception.BusinessConflictException;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.UserRepository;
import com.ems.security.service.AccessRoleAssignmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserAdministrationServiceUuidTest {

    @Mock private UserRepository userRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AccessRoleAssignmentService accessRoleAssignmentService;

    @InjectMocks private UserAdministrationServiceImpl service;

    @Test
    void cannotDisableTheLastEnabledAdministrator() {
        User administrator = User.builder()
                .id(9L)
                .username("only-admin")
                .role(Role.ROLE_ADMIN)
                .enabled(true)
                .build();
        when(userRepository.findById(9L)).thenReturn(Optional.of(administrator));
        when(userRepository.lockEnabledAdministrators(Role.ROLE_ADMIN))
                .thenReturn(List.of(administrator));

        assertThrows(BusinessConflictException.class, () -> service.disableUser(9L));

        verify(userRepository, never()).save(administrator);
    }

    @Test
    void cannotDeleteTheLastEnabledAdministrator() {
        User administrator = User.builder()
                .id(9L)
                .username("only-admin")
                .role(Role.ROLE_ADMIN)
                .enabled(true)
                .build();
        when(userRepository.findById(9L)).thenReturn(Optional.of(administrator));
        when(userRepository.lockEnabledAdministrators(Role.ROLE_ADMIN))
                .thenReturn(List.of(administrator));

        assertThrows(BusinessConflictException.class, () -> service.deleteUser(9L));

        verify(userRepository, never()).delete(administrator);
    }

    @Test
    void cannotDemoteTheLastEnabledAdministrator() {
        User administrator = User.builder()
                .id(9L)
                .username("only-admin")
                .role(Role.ROLE_ADMIN)
                .enabled(true)
                .build();
        Employee employee = Employee.builder().id(22L).build();
        UserRequest request = new UserRequest();
        request.setEmployeeId(22L);
        request.setUsername("only-admin");
        request.setRole(Role.ROLE_HR_MANAGER);
        when(userRepository.findById(9L)).thenReturn(Optional.of(administrator));
        when(employeeRepository.findById(22L)).thenReturn(Optional.of(employee));
        when(userRepository.lockEnabledAdministrators(Role.ROLE_ADMIN))
                .thenReturn(List.of(administrator));

        assertThrows(BusinessConflictException.class, () -> service.updateUser(9L, request));

        verify(userRepository, never()).save(administrator);
    }

    @Test
    void updateUserResolvesEmployeeByPublicUuid() {
        UUID employeePublicId = UUID.randomUUID();
        Employee employee = Employee.builder()
                .id(22L)
                .firstName("Amina")
                .lastName("Otieno")
                .build();
        User user = User.builder()
                .id(9L)
                .username("amina")
                .password("encoded")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .build();
        UserRequest request = new UserRequest();
        request.setEmployeePublicId(employeePublicId);
        request.setUsername("amina.updated");
        request.setRole(Role.ROLE_HR_MANAGER);

        when(userRepository.findById(9L)).thenReturn(Optional.of(user));
        when(employeeRepository.findByPublicId(employeePublicId)).thenReturn(Optional.of(employee));
        when(userRepository.save(user)).thenReturn(user);

        var response = service.updateUser(9L, request);

        assertEquals(22L, response.getEmployeeId());
        assertEquals("amina.updated", response.getUsername());
        verify(employeeRepository).findByPublicId(employeePublicId);
        verify(employeeRepository, never()).findById(org.mockito.ArgumentMatchers.any());
        verify(accessRoleAssignmentService).synchronizeBuiltInRole(user);
    }

    @Test
    void updateUserRejectsAmbiguousEmployeeIdentifiers() {
        User user = User.builder()
                .id(9L)
                .username("amina")
                .password("encoded")
                .role(Role.ROLE_EMPLOYEE)
                .enabled(true)
                .build();
        UserRequest request = new UserRequest();
        request.setEmployeeId(22L);
        request.setEmployeePublicId(UUID.randomUUID());
        request.setUsername("amina");
        request.setRole(Role.ROLE_EMPLOYEE);
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));

        assertThrows(IllegalArgumentException.class, () -> service.updateUser(9L, request));
        verify(employeeRepository, never()).findById(org.mockito.ArgumentMatchers.any());
        verify(employeeRepository, never()).findByPublicId(org.mockito.ArgumentMatchers.any());
        verify(userRepository, never()).save(user);
    }
}
