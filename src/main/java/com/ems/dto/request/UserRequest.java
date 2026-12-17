package com.ems.dto.request;

import com.ems.entity.Role;
import jakarta.validation.constraints.AssertTrue;

import java.util.UUID;
import lombok.Data;

@Data
public class UserRequest {

    /** Legacy numeric identifier retained for existing clients. */
    private Long employeeId;

    private UUID employeePublicId;

    private String username;

    private String password;

    private Role role;

    @AssertTrue(message = "Provide exactly one of employeeId or employeePublicId.")
    public boolean isEmployeeIdentifierValid() {
        return (employeeId == null) != (employeePublicId == null);
    }
}
