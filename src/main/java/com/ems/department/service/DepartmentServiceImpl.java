package com.ems.department.service;

import com.ems.department.dto.request.DepartmentRequest;
import com.ems.department.dto.response.DepartmentResponse;
import com.ems.department.mapper.DepartmentMapper;
import com.ems.department.repository.DepartmentRepository;
import com.ems.entity.Department;
import com.ems.exception.DuplicateResourceException;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.SystemLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class DepartmentServiceImpl implements DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final SystemLogService systemLogService;

    @Override
    public DepartmentResponse createDepartment(DepartmentRequest request) {
        if (departmentRepository.existsByName(request.getName())) {
            throw new DuplicateResourceException("Department name already exists.");
        }
        if (departmentRepository.existsByCode(request.getCode())) {
            throw new DuplicateResourceException("Department code already exists.");
        }

        Department savedDepartment = departmentRepository.save(DepartmentMapper.toEntity(request));
        systemLogService.saveLog("Administrator", "ADMIN", "CREATE DEPARTMENT",
                "Created department: " + savedDepartment.getName());
        return DepartmentMapper.toResponse(savedDepartment);
    }

    @Override
    public List<DepartmentResponse> getAllDepartments() {
        return departmentRepository.findAll().stream().map(DepartmentMapper::toResponse).toList();
    }

    @Override
    public DepartmentResponse getDepartmentByPublicId(UUID publicId) {
        Department department = departmentRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
        return DepartmentMapper.toResponse(department);
    }

    @Override
    public DepartmentResponse getDepartmentById(Long id) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));
        return DepartmentMapper.toResponse(department);
    }

    @Override
    public DepartmentResponse updateDepartment(UUID publicId, DepartmentRequest request) {
        Long internalId = departmentRepository.findByPublicId(publicId)
                .map(Department::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
        return updateDepartment(internalId, request);
    }

    @Override
    public DepartmentResponse updateDepartment(Long id, DepartmentRequest request) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));
        department.setName(request.getName());
        department.setCode(request.getCode());
        Department updatedDepartment = departmentRepository.save(department);
        systemLogService.saveLog("Administrator", "ADMIN", "UPDATE DEPARTMENT",
                "Updated department: " + updatedDepartment.getName());
        return DepartmentMapper.toResponse(updatedDepartment);
    }

    @Override
    public void deleteDepartment(UUID publicId) {
        Long internalId = departmentRepository.findByPublicId(publicId)
                .map(Department::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
        deleteDepartment(internalId);
    }

    @Override
    public void deleteDepartment(Long id) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));
        String departmentName = department.getName();
        departmentRepository.delete(department);
        systemLogService.saveLog("Administrator", "ADMIN", "DELETE DEPARTMENT",
                "Deleted department: " + departmentName);
    }
}
