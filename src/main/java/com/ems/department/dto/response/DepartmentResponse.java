package com.ems.department.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentResponse {

    /** Legacy internal identifier retained during the compatibility phase. */
    private Long id;
    private UUID publicId;
    private String name;
    private String code;
}
