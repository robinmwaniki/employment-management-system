package com.ems.service.interfaces;

import org.springframework.web.multipart.MultipartFile;
import java.util.Optional;
import java.util.UUID;

public interface PhotoService {
    void storePhoto(Long employeeId, MultipartFile file);
    void storePhoto(UUID employeePublicId, MultipartFile file);
    Optional<PhotoContent> findPhoto(Long employeeId);
    Optional<PhotoContent> findPhoto(UUID employeePublicId);

    record PhotoContent(String contentType, byte[] data) {}
}
