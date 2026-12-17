package com.ems.service.impl;

import com.ems.entity.Employee;
import com.ems.exception.ResourceNotFoundException;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.ems.service.interfaces.PhotoService;
import com.ems.service.interfaces.SystemLogService;
import com.ems.storage.PhotoStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

/**
 * Validates employee photos before delegating persistence to the configured
 * private storage adapter. Client filenames and content types are never used.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PhotoServiceImpl implements PhotoService {

    private static final long MAX_BYTES = 2L * 1024 * 1024;

    private final PhotoStorage photoStorage;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final SystemLogService systemLogService;

    @Override
    @PreAuthorize("hasAuthority('employee.update')")
    public void storePhoto(Long employeeId, MultipartFile file) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with id: " + employeeId));
        validateAndStore(employee, file);
    }

    private void validateAndStore(Employee employee, MultipartFile file) {
        Long employeeId = employee.getId();
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please choose a photo to upload.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("The photo must be 2 MB or smaller.");
        }

        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read the uploaded photo.", exception);
        }

        String contentType = detectContentType(data);
        if (contentType == null) {
            throw new IllegalArgumentException("Only JPEG, PNG or WebP images are allowed.");
        }

        photoStorage.store(employeeId, contentType, data);

        // Retain the existing cache-busting marker on the employee row.
        employee.setProfilePhoto(String.valueOf(System.currentTimeMillis()));

        systemLogService.saveLog(
                "System",
                "ADMIN",
                "UPDATE PHOTO",
                "Updated profile photo of employee "
                        + employee.getFirstName() + " " + employee.getLastName());
    }

    @Override
    @PreAuthorize("hasAuthority('employee.update')")
    public void storePhoto(UUID employeePublicId, MultipartFile file) {
        Employee employee = employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found."));
        storePhoto(employee.getId(), file);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('employee.read')")
    public Optional<PhotoContent> findPhoto(UUID employeePublicId) {
        Employee employee = employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found."));
        return findPhoto(employee.getId());
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('employee.read')")
    public Optional<PhotoContent> findPhoto(Long employeeId) {
        return photoStorage.find(employeeId)
                .map(photo -> new PhotoContent(photo.contentType(), photo.data()));
    }

    @Override
    @PreAuthorize("hasAuthority('employee.self.update')")
    public void storeOwnPhoto(MultipartFile file) {
        String username = currentUsername();
        Employee employee = userRepository.findByUsername(username)
                .map(com.ems.entity.User::getEmployee)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (employee == null) {
            throw new ResourceNotFoundException("No employee profile is linked to this account.");
        }
        storePhotoForResolvedEmployee(employee, file);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('employee.self.read')")
    public Optional<PhotoContent> findOwnPhoto() {
        String username = currentUsername();
        Employee employee = userRepository.findByUsername(username)
                .map(com.ems.entity.User::getEmployee)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (employee == null) {
            throw new ResourceNotFoundException("No employee profile is linked to this account.");
        }
        return findPhotoForResolvedEmployee(employee.getId());
    }

    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getName();
    }

    private void storePhotoForResolvedEmployee(Employee employee, MultipartFile file) {
        validateAndStore(employee, file);
    }

    private Optional<PhotoContent> findPhotoForResolvedEmployee(Long employeeId) {
        return photoStorage.find(employeeId)
                .map(photo -> new PhotoContent(photo.contentType(), photo.data()));
    }

    /** Returns a trusted image media type based on file signature bytes. */
    private static String detectContentType(byte[] data) {
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xFF
                && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G'
                && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return "image/png";
        }
        if (data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
