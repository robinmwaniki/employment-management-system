package com.ems.employee.controller;

import com.ems.employee.dto.request.EmployeeRequest;
import com.ems.employee.dto.response.EmployeeResponse;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.EmployeeService;
import com.ems.service.interfaces.PhotoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;
    private final PhotoService photoService;

    @PreAuthorize("hasAuthority('employee.create')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeResponse createEmployee(
            @Valid @RequestBody EmployeeRequest request) {
        return employeeService.createEmployee(request);
    }

    @PreAuthorize("hasAuthority('employee.read')")
    @GetMapping
    public Page<EmployeeResponse> getAllEmployees(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return employeeService.getAllEmployees(page, size);
    }

    @PreAuthorize("hasAuthority('employee.read')")
    @GetMapping("/search")
    public Page<EmployeeResponse> searchEmployees(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return employeeService.searchEmployees(keyword, page, size);
    }

    @PreAuthorize("hasAuthority('employee.read')")
    @GetMapping("/{id}")
    public EmployeeResponse getEmployeeById(@PathVariable Long id) {
        return employeeService.getEmployeeById(id);
    }

    @PreAuthorize("hasAuthority('employee.read')")
    @GetMapping("/public/{publicId}")
    public EmployeeResponse getEmployeeByPublicId(@PathVariable UUID publicId) {
        return employeeService.getEmployeeByPublicId(publicId);
    }

    @PreAuthorize("hasAuthority('employee.update')")
    @PutMapping("/{id}")
    public EmployeeResponse updateEmployee(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeRequest request) {
        return employeeService.updateEmployee(id, request);
    }

    @PreAuthorize("hasAuthority('employee.update')")
    @PutMapping("/public/{publicId}")
    public EmployeeResponse updateEmployeeByPublicId(
            @PathVariable UUID publicId,
            @Valid @RequestBody EmployeeRequest request) {
        return employeeService.updateEmployee(publicId, request);
    }

    @PreAuthorize("hasAuthority('employee.delete')")
    @DeleteMapping("/public/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmployeeByPublicId(@PathVariable UUID publicId) {
        employeeService.deleteEmployee(publicId);
    }

    @PreAuthorize("hasAuthority('employee.delete')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmployee(@PathVariable Long id) {
        employeeService.deleteEmployee(id);
    }

    @PreAuthorize("hasAuthority('employee.update')")
    @PostMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public String uploadEmployeePhoto(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        photoService.storePhoto(id, file);
        return "Profile photo uploaded successfully.";
    }

    @PreAuthorize("hasAuthority('employee.read')")
    @GetMapping("/{id}/photo")
    public ResponseEntity<byte[]> getEmployeePhoto(@PathVariable Long id) {
        var photo = photoService.findPhoto(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee does not have a profile photo."));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .body(photo.data());
    }

    @PreAuthorize("hasAuthority('employee.update')")
    @PostMapping(value = "/public/{publicId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public String uploadEmployeePhotoByPublicId(
            @PathVariable UUID publicId,
            @RequestParam("file") MultipartFile file) {
        photoService.storePhoto(publicId, file);
        return "Profile photo uploaded successfully.";
    }

    @PreAuthorize("hasAuthority('employee.read')")
    @GetMapping("/public/{publicId}/photo")
    public ResponseEntity<byte[]> getEmployeePhotoByPublicId(@PathVariable UUID publicId) {
        var photo = photoService.findPhoto(publicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee does not have a profile photo."));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .body(photo.data());
    }
}
