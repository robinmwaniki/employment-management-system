package com.ems.dto.response;

import com.ems.entity.Role;
import lombok.Builder;
import lombok.Data;
import java.util.UUID;

@Data
@Builder
public class UserResponse {

    private Long id;
    private UUID publicId;

    private Long employeeId;

    private String employeeName;

    private String username;

    private Role role;

    private Boolean enabled;

}