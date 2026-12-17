package com.ems.service.impl;

import com.ems.department.repository.DepartmentRepository;
import com.ems.employee.dto.request.EmployeeRequest;
import com.ems.dto.request.ProfileUpdateRequest;
import com.ems.employee.dto.response.EmployeeResponse;
import com.ems.entity.Department;
import com.ems.entity.Employee;
import com.ems.employee.mapper.EmployeeMapper;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.ems.service.interfaces.EmployeeService;
import com.ems.service.interfaces.SystemLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class EmployeeServiceImpl implements EmployeeService {
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final SystemLogService systemLogService;

    @Override
    @PreAuthorize("hasAuthority('employee.create')")
    public EmployeeResponse createEmployee(EmployeeRequest request) {
        if (employeeRepository.existsByEmail(request.getEmail())) throw new IllegalArgumentException("Email already exists.");
        if (employeeRepository.existsByPhoneNumber(request.getPhoneNumber())) throw new IllegalArgumentException("Phone number already exists.");
        Department department = resolveDepartment(request.getDepartmentId(), request.getDepartmentPublicId());
        Employee employee = Employee.builder()
                .firstName(request.getFirstName()).lastName(request.getLastName())
                .email(request.getEmail()).phoneNumber(request.getPhoneNumber())
                .salary(request.getSalary()).hireDate(request.getHireDate()).department(department)
                .kraPin(normalizeIdentifier(request.getKraPin()))
                .nssfNumber(normalizeIdentifier(request.getNssfNumber()))
                .shaNumber(normalizeIdentifier(request.getShaNumber())).build();
        Employee saved = employeeRepository.saveAndFlush(employee);
        systemLogService.saveLog("HR Admin", "ADMIN", "CREATE EMPLOYEE",
                "Created employee " + saved.getFirstName() + " " + saved.getLastName());
        return EmployeeMapper.toResponse(saved);
    }

    @Override @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('employee.read')")
    public Page<EmployeeResponse> getAllEmployees(int page, int size) {
        return employeeRepository.findAll(PageRequest.of(page, size)).map(EmployeeMapper::toResponse);
    }

    @Override @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('employee.read')")
    public Page<EmployeeResponse> searchEmployees(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return employeeRepository.findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
                keyword, keyword, pageable).map(EmployeeMapper::toResponse);
    }

    @Override @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('employee.read')")
    public EmployeeResponse getEmployeeById(Long id) { return EmployeeMapper.toResponse(findEmployee(id)); }

    @Override @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('employee.read')")
    public EmployeeResponse getEmployeeByPublicId(UUID publicId) {
        Employee employee = employeeRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found."));
        return EmployeeMapper.toResponse(employee);
    }

    @Override
    @PreAuthorize("hasAuthority('employee.update')")
    public EmployeeResponse updateEmployee(UUID publicId, EmployeeRequest request) {
        Long internalId = employeeRepository.findByPublicId(publicId)
                .map(Employee::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found."));
        return updateEmployee(internalId, request);
    }

    @Override
    @PreAuthorize("hasAuthority('employee.update')")
    public EmployeeResponse updateEmployee(Long id, EmployeeRequest request) {
        Employee employee = findEmployee(id);
        Department department = resolveDepartment(request.getDepartmentId(), request.getDepartmentPublicId());
        requireUniqueContact(id, request.getEmail(), request.getPhoneNumber());
        employee.setFirstName(request.getFirstName());
        employee.setLastName(request.getLastName());
        employee.setEmail(request.getEmail());
        employee.setPhoneNumber(request.getPhoneNumber());
        employee.setSalary(request.getSalary());
        employee.setHireDate(request.getHireDate());
        employee.setDepartment(department);
        if (request.getKraPin() != null) employee.setKraPin(normalizeIdentifier(request.getKraPin()));
        if (request.getNssfNumber() != null) employee.setNssfNumber(normalizeIdentifier(request.getNssfNumber()));
        if (request.getShaNumber() != null) employee.setShaNumber(normalizeIdentifier(request.getShaNumber()));
        Employee saved = employeeRepository.saveAndFlush(employee);
        systemLogService.saveLog("HR Admin", "ADMIN", "UPDATE EMPLOYEE",
                "Updated employee " + saved.getFirstName() + " " + saved.getLastName());
        return EmployeeMapper.toResponse(saved);
    }

    /** Returns only the employee profile linked to the authenticated principal. */
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('employee.self.read')")
    public EmployeeResponse getOwnProfile() {
        Employee employee = currentEmployee();
        return EmployeeMapper.toResponse(employee);
    }

    /** Self-service edits cannot change salary, department, hire date or statutory identifiers. */
    @Override
    @PreAuthorize("hasAuthority('employee.self.update')")
    public EmployeeResponse updateOwnProfile(ProfileUpdateRequest request) {
        Employee employee = currentEmployee();
        Long employeeId = employee.getId();
        requireUniqueContact(employeeId, request.getEmail(), request.getPhoneNumber());
        employee.setFirstName(request.getFirstName().trim());
        employee.setLastName(request.getLastName().trim());
        employee.setEmail(request.getEmail().trim());
        employee.setPhoneNumber(request.getPhoneNumber().trim());
        systemLogService.saveLog("System", "EMPLOYEE", "UPDATE PROFILE", "Employee updated their own contact details");
        return EmployeeMapper.toResponse(employee);
    }

    private Employee currentEmployee() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        com.ems.entity.User user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getEmployee() == null) {
            throw new ResourceNotFoundException("No employee profile is linked to this account.");
        }
        return user.getEmployee();
    }

    @Override
    @PreAuthorize("hasAuthority('employee.delete')")
    public void deleteEmployee(UUID publicId) {
        Long internalId = employeeRepository.findByPublicId(publicId)
                .map(Employee::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found."));
        deleteEmployee(internalId);
    }

    @Override
    @PreAuthorize("hasAuthority('employee.delete')")
    public void deleteEmployee(Long id) {
        Employee employee = findEmployee(id);
        systemLogService.saveLog("HR Admin", "ADMIN", "DELETE EMPLOYEE",
                "Deleted employee " + employee.getFirstName() + " " + employee.getLastName());
        employeeRepository.delete(employee);
    }

    private Employee findEmployee(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));
    }

    private void requireUniqueContact(Long employeeId, String email, String phoneNumber) {
        employeeRepository.findByEmail(email.trim()).filter(other -> !other.getId().equals(employeeId))
                .ifPresent(other -> { throw new IllegalArgumentException("Email already exists."); });
        employeeRepository.findByPhoneNumber(phoneNumber.trim()).filter(other -> !other.getId().equals(employeeId))
                .ifPresent(other -> { throw new IllegalArgumentException("Phone number already exists."); });
    }

    private static String normalizeIdentifier(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
    private Department resolveDepartment(Long departmentId, UUID departmentPublicId) {
        if (departmentId != null && departmentPublicId != null) {
            throw new IllegalArgumentException("Provide either departmentId or departmentPublicId, not both.");
        }
        if (departmentId == null && departmentPublicId == null) {
            throw new IllegalArgumentException("A department identifier is required.");
        }
        if (departmentId != null) {
            return departmentRepository.findById(departmentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
        }
        return departmentRepository.findByPublicId(departmentPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with public id: " + departmentPublicId));
    }
}
