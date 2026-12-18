package com.ems.performance.controller;

import com.ems.dto.request.PerformanceRequest;
import com.ems.dto.response.PerformanceResponse;
import com.ems.service.interfaces.PerformanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/performance")
@RequiredArgsConstructor
public class PerformanceController {

    private final PerformanceService performanceService;

    @PreAuthorize("hasAuthority('performance.create')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PerformanceResponse createReview(
            @RequestBody PerformanceRequest request) {

        return performanceService.createReview(request);
    }

    @PreAuthorize("hasAuthority('performance.read')")
    @GetMapping("/{id}")
    public PerformanceResponse getReview(
            @PathVariable Long id) {

        return performanceService.getReviewById(id);
    }

    @PreAuthorize("hasAuthority('performance.read')")
    @GetMapping
    public Page<PerformanceResponse> getAllReviews(

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size) {

        return performanceService.getAllReviews(page, size);
    }

    @PreAuthorize("hasAuthority('performance.read')")
    @GetMapping("/employee/{employeeId}")
    public Page<PerformanceResponse> getEmployeeReviews(

            @PathVariable Long employeeId,

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size) {

        return performanceService.getEmployeeReviews(
                employeeId,
                page,
                size);
    }

    @PreAuthorize("hasAuthority('performance.update')")
    @PutMapping("/{id}")
    public PerformanceResponse updateReview(
            @PathVariable Long id,
            @RequestBody PerformanceRequest request) {

        return performanceService.updateReview(id, request);
    }

    @PreAuthorize("hasAuthority('performance.delete')")
    @DeleteMapping("/{id}")
    public void deleteReview(
            @PathVariable Long id) {

        performanceService.deleteReview(id);
    }

    @PreAuthorize("hasAuthority('performance.read')")
    @GetMapping("/employee/public/{employeePublicId}")
    public Page<PerformanceResponse> getEmployeeReviewsByPublicId(
            @PathVariable java.util.UUID employeePublicId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return performanceService.getEmployeeReviews(employeePublicId, page, size);
    }

    @PreAuthorize("hasAuthority('performance.read')")
    @GetMapping("/public/{publicId}")
    public PerformanceResponse getReviewByPublicId(@PathVariable java.util.UUID publicId) {
        return performanceService.getReviewByPublicId(publicId);
    }

    @PreAuthorize("hasAuthority('performance.update')")
    @PutMapping("/public/{publicId}")
    public PerformanceResponse updateReviewByPublicId(
            @PathVariable java.util.UUID publicId,
            @RequestBody PerformanceRequest request) {
        return performanceService.updateReviewByPublicId(publicId, request);
    }

    @PreAuthorize("hasAuthority('performance.delete')")
    @DeleteMapping("/public/{publicId}")
    public void deleteReviewByPublicId(@PathVariable java.util.UUID publicId) {
        performanceService.deleteReviewByPublicId(publicId);
    }

}
