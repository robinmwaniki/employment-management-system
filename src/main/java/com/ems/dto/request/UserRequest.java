package com.ems.dto.request;

import com.ems.entity.Role;
import lombok.Data;

import java.util.UUID;

@Data
public class UserRequest {

    /** Legacy numeric reference retained for compatibility. */
    private Long employeeId;

    private UUID employeePublicId;

    private String username;

    private String password;

    private Role role;

}