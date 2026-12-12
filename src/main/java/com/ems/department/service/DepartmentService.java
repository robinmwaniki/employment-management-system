package com.ems.department.service;

import com.ems.department.dto.request.DepartmentRequest;
import com.ems.department.dto.response.DepartmentResponse;

import java.util.List;
import java.util.UUID;

/**
 * Application service contract owned by the department domain.
 */
public interface DepartmentService {

    DepartmentResponse createDepartment(DepartmentRequest request);

    List<DepartmentResponse> getAllDepartments();

    DepartmentResponse getDepartmentById(Long id);

    DepartmentResponse getDepartmentByPublicId(UUID publicId);

    DepartmentResponse updateDepartment(Long id, DepartmentRequest request);

    DepartmentResponse updateDepartment(UUID publicId, DepartmentRequest request);

    void deleteDepartment(Long id);

    void deleteDepartment(UUID publicId);
}
