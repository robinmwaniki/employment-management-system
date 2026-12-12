package com.ems.employee.mapper;

import com.ems.employee.dto.response.EmployeeResponse;
import com.ems.entity.Employee;

/** Maps Employee persistence entities to the public employee response contract. */
public class EmployeeMapper {
    private EmployeeMapper() {}

    public static EmployeeResponse toResponse(Employee employee) {
        return EmployeeResponse.builder()
                .id(employee.getId())
                .publicId(employee.getPublicId())
                .firstName(employee.getFirstName())
                .lastName(employee.getLastName())
                .email(employee.getEmail())
                .phoneNumber(employee.getPhoneNumber())
                .salary(employee.getSalary())
                .hireDate(employee.getHireDate())
                .departmentId(employee.getDepartment().getId())
                .departmentPublicId(employee.getDepartment().getPublicId())
                .departmentName(employee.getDepartment().getName())
                .profilePhoto(employee.getProfilePhoto())
                .kraPin(employee.getKraPin())
                .nssfNumber(employee.getNssfNumber())
                .shaNumber(employee.getShaNumber())
                .build();
    }
}
