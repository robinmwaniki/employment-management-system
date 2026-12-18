package com.ems.mapper;

import com.ems.dto.response.EmployeeResponse;
import com.ems.entity.Employee;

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
                .departmentName(employee.getDepartment().getName())
                .profilePhoto(employee.getProfilePhoto())
                .kraPin(employee.getKraPin())
                .nssfNumber(employee.getNssfNumber())
                .shaNumber(employee.getShaNumber())
                .build();
    }
}
