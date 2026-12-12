package com.ems.employee.dto.response;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Stable response contract returned by employee operations and employee reports. */
@Data
@Builder
public class EmployeeResponse {
    /** Legacy internal identifier retained during the compatibility phase. */
    private Long id;
    /** Stable externally safe resource identifier. */
    private UUID publicId;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private BigDecimal salary;
    private LocalDate hireDate;
    private Long departmentId;
    private UUID departmentPublicId;
    private String departmentName;
    private String profilePhoto;
    private String kraPin;
    private String nssfNumber;
    private String shaNumber;
}
