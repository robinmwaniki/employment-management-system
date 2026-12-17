package com.ems.department.mapper;

import com.ems.department.dto.request.DepartmentRequest;
import com.ems.department.dto.response.DepartmentResponse;
import com.ems.entity.Department;

public final class DepartmentMapper {

    private DepartmentMapper() {
    }

    public static Department toEntity(DepartmentRequest request) {
        return Department.builder()
                .name(request.getName())
                .code(request.getCode())
                .build();
    }

    public static DepartmentResponse toResponse(Department department) {
        return DepartmentResponse.builder()
                .id(department.getId())
                .publicId(department.getPublicId())
                .name(department.getName())
                .code(department.getCode())
                .build();
    }
}
