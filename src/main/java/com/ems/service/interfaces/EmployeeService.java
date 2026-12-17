package com.ems.service.interfaces;

import com.ems.employee.dto.request.EmployeeRequest;
import com.ems.dto.request.ProfileUpdateRequest;
import com.ems.employee.dto.response.EmployeeResponse;
import org.springframework.data.domain.Page;
import java.util.UUID;

public interface EmployeeService {

    EmployeeResponse createEmployee(EmployeeRequest request);

    Page<EmployeeResponse> getAllEmployees(int page, int size);

    Page<EmployeeResponse> searchEmployees(String keyword, int page, int size);

    EmployeeResponse getEmployeeById(Long id);

    EmployeeResponse getEmployeeByPublicId(UUID publicId);

    EmployeeResponse updateEmployee(Long id, EmployeeRequest request);

    EmployeeResponse updateEmployee(UUID publicId, EmployeeRequest request);

    /**
     * Self-service update: changes only name, email and phone number.
     */
    EmployeeResponse getOwnProfile();

    EmployeeResponse updateOwnProfile(ProfileUpdateRequest request);

    void deleteEmployee(Long id);

    void deleteEmployee(UUID publicId);
}
