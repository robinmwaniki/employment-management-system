package com.ems.department.controller;

import com.ems.department.dto.request.DepartmentRequest;
import com.ems.department.dto.response.DepartmentResponse;
import com.ems.department.service.DepartmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @PreAuthorize("hasAuthority('department.create')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponse createDepartment(@Valid @RequestBody DepartmentRequest request) {
        return departmentService.createDepartment(request);
    }

    @PreAuthorize("hasAnyAuthority('department.read', 'ROLE_EMPLOYEE')")
    @GetMapping
    public List<DepartmentResponse> getAllDepartments() {
        return departmentService.getAllDepartments();
    }

    @PreAuthorize("hasAnyAuthority('department.read', 'ROLE_EMPLOYEE')")
    @GetMapping("/{id}")
    public DepartmentResponse getDepartmentById(@PathVariable Long id) {
        return departmentService.getDepartmentById(id);
    }

    @PreAuthorize("hasAnyAuthority('department.read', 'ROLE_EMPLOYEE')")
    @GetMapping("/public/{publicId}")
    public DepartmentResponse getDepartmentByPublicId(@PathVariable UUID publicId) {
        return departmentService.getDepartmentByPublicId(publicId);
    }

    @PreAuthorize("hasAuthority('department.update')")
    @PutMapping("/{id}")
    public DepartmentResponse updateDepartment(
            @PathVariable Long id,
            @Valid @RequestBody DepartmentRequest request) {
        return departmentService.updateDepartment(id, request);
    }

    @PreAuthorize("hasAuthority('department.update')")
    @PutMapping("/public/{publicId}")
    public DepartmentResponse updateDepartmentByPublicId(
            @PathVariable UUID publicId,
            @Valid @RequestBody DepartmentRequest request) {
        return departmentService.updateDepartment(publicId, request);
    }

    @PreAuthorize("hasAuthority('department.delete')")
    @DeleteMapping("/public/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDepartmentByPublicId(@PathVariable UUID publicId) {
        departmentService.deleteDepartment(publicId);
    }

    @PreAuthorize("hasAuthority('department.delete')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDepartment(@PathVariable Long id) {
        departmentService.deleteDepartment(id);
    }
}
