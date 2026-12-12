package com.ems.service.impl;

import com.ems.dto.request.UserRequest;
import com.ems.dto.response.UserResponse;
import com.ems.entity.Employee;
import com.ems.entity.User;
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
    public UserResponse updateUser(UUID publicId, UserRequest request) {
        Long internalId = userRepository.findByPublicId(publicId)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return updateUser(internalId, request);
    }

    @Override
    public UserResponse updateUser(Long id,
                                   UserRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        Employee employee = employeeRepository.findById(request.getEmployeeId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Employee not found"));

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
    public UserResponse getUserByPublicId(UUID publicId) {
        User user = userRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return UserMapper.toResponse(user);
    }

    @Override
    public UserResponse getUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        return UserMapper.toResponse(user);
    }

    @Override
    public Page<UserResponse> getAllUsers(int page,
                                          int size) {

        return userRepository.findAll(PageRequest.of(page, size))
                .map(UserMapper::toResponse);
    }

    @Override
    public void deleteUser(UUID publicId) {
        Long internalId = userRepository.findByPublicId(publicId)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        deleteUser(internalId);
    }

    @Override
    public void deleteUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        userRepository.delete(user);
    }

    @Override
    public UserResponse enableUser(UUID publicId) {
        Long internalId = userRepository.findByPublicId(publicId)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return enableUser(internalId);
    }

    @Override
    public UserResponse enableUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        user.setEnabled(true);

        return UserMapper.toResponse(
                userRepository.save(user));
    }

    @Override
    public UserResponse disableUser(UUID publicId) {
        Long internalId = userRepository.findByPublicId(publicId)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return disableUser(internalId);
    }

    @Override
    public UserResponse disableUser(Long id) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        user.setEnabled(false);

        return UserMapper.toResponse(
                userRepository.save(user));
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
                    .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        }
        return employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
    }

}
