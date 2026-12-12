package com.ems.dto.response;

import java.util.UUID;

public record CompanyProfileResponse(
        UUID publicId,
        String companyName,
        String kraPin,
        String nssfEmployerNumber,
        String shaEmployerNumber,
        String address,
        String phoneNumber,
        String email) {
}
