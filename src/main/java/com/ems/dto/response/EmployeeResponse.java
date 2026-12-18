package com.ems.dto.response;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
public class EmployeeResponse {
    private Long id;
    private UUID publicId;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private BigDecimal salary;
    private LocalDate hireDate;
    private Long departmentId;
    private String departmentName;
    private String profilePhoto;
    private String kraPin;
    private String nssfNumber;
    private String shaNumber;
}
