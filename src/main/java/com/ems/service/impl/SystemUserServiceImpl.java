package com.ems.service.impl;

import com.ems.dto.request.UserRequest;
import com.ems.dto.response.UserResponse;
import com.ems.entity.Employee;
import com.ems.entity.User;
import com.ems.exception.BusinessConflictException;
import com.ems.exception.DuplicateResourceException;
import com.ems.exception.ResourceNotFoundException;
import com.ems.mapper.UserMapper;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.UserRepository;
import com.ems.service.interfaces.UserService;
import com.ems.security.service.AccessRoleAssignmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
    @Transactional
public class SystemUserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessRoleAssignmentService accessRoleAssignmentService;

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse createUser(UserRequest request) {

        Employee employee = resolveEmployee(request.getEmployeeId(), request.getEmployeePublicId());

        if (userRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateResourceException("Username already exists.");
        }

        if (userRepository.existsByEmployee(employee)) {
            throw new DuplicateResourceException("This employee already has an account.");
        }

        User user = User.builder()
                .employee(employee)
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .enabled(true)
                .build();

        accessRoleAssignmentService.synchronizeBuiltInRole(user);
        return UserMapper.toResponse(
                userRepository.save(user));
    }

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse updateUser(UUID publicId, UserRequest request) {
        Long internalId = userRepository.findByPublicId(publicId)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return updateUser(internalId, request);
    }

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse updateUser(Long id,
                                   UserRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        Employee employee = resolveEmployee(request.getEmployeeId(), request.getEmployeePublicId());

        if (user.getRole() == com.ems.entity.Role.ROLE_ADMIN
                && Boolean.TRUE.equals(user.getEnabled())
                && request.getRole() != com.ems.entity.Role.ROLE_ADMIN) {
            requireAnotherEnabledAdministrator(user);
        }

        user.setEmployee(employee);
        user.setUsername(request.getUsername());

        if (request.getPassword() != null &&
                !request.getPassword().isBlank()) {

            user.setPassword(
                    passwordEncoder.encode(request.getPassword()));
        }

        user.setRole(request.getRole());
        accessRoleAssignmentService.synchronizeBuiltInRole(user);

        return UserMapper.toResponse(
                userRepository.save(user));
    }

    @Override
    @PreAuthorize("hasAuthority('user.read')")
    public UserResponse getUserByPublicId(UUID publicId) {
        User user = userRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return UserMapper.toResponse(user);
    }

    @Override
    @PreAuthorize("hasAuthority('user.read')")
    public UserResponse getUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        return UserMapper.toResponse(user);
    }

    @Override
    @PreAuthorize("hasAuthority('user.read')")
    public Page<UserResponse> getAllUsers(int page,
                                          int size) {

        return userRepository.findAll(PageRequest.of(page, size))
                .map(UserMapper::toResponse);
    }

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public void deleteUser(UUID publicId) {
        Long internalId = userRepository.findByPublicId(publicId)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        deleteUser(internalId);
    }

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public void deleteUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        requireAnotherEnabledAdministrator(user);
        userRepository.delete(user);
    }

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse enableUser(UUID publicId) {
        Long internalId = userRepository.findByPublicId(publicId)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return enableUser(internalId);
    }

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse enableUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        user.setEnabled(true);

        return UserMapper.toResponse(
                userRepository.save(user));
    }

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse disableUser(UUID publicId) {
        Long internalId = userRepository.findByPublicId(publicId)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return disableUser(internalId);
    }

    @Override
    @PreAuthorize("hasAuthority('user.manage')")
    public UserResponse disableUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        requireAnotherEnabledAdministrator(user);
        user.setEnabled(false);

        return UserMapper.toResponse(
                userRepository.save(user));
    }

    /**
     * Prevents deleting, disabling, or demoting the final enabled administrator.
     * The repository locks the active administrator rows in stable ID order so
     * concurrent account changes cannot both pass using the same stale count.
     */
    private void requireAnotherEnabledAdministrator(User target) {
        if (target.getRole() != com.ems.entity.Role.ROLE_ADMIN
                || !Boolean.TRUE.equals(target.getEnabled())) {
            return;
        }

        if (userRepository.lockEnabledAdministrators(com.ems.entity.Role.ROLE_ADMIN).size() <= 1) {
            throw new BusinessConflictException(
                    "The last enabled administrator cannot be disabled, deleted, or demoted.");
        }
    }

    private Employee resolveEmployee(Long employeeId, UUID employeePublicId) {
        if (employeeId != null && employeePublicId != null) {
            throw new IllegalArgumentException("Provide either employeeId or employeePublicId, not both.");
        }
        if (employeeId == null && employeePublicId == null) {
            throw new IllegalArgumentException("An employee identifier is required.");
        }
        if (employeeId != null) {
            return employeeRepository.findById(employeeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Employee not found."));
        }
        return employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found."));
    }
}
