package com.ems.dto.response;

import com.ems.entity.Role;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class UserResponse {

    /** Legacy internal identifier retained during the compatibility phase. */
    private Long id;
    private UUID publicId;
    private Long employeeId;
    private UUID employeePublicId;
    private String employeeName;
    private String username;
    private Role role;
    private Boolean enabled;
}
