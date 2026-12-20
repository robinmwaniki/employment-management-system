package com.ems.service.impl;

import com.ems.dto.request.PerformanceRequest;
import com.ems.dto.response.PerformanceResponse;
import com.ems.entity.Employee;
import com.ems.entity.PerformanceReview;
import com.ems.exception.ResourceNotFoundException;
import com.ems.mapper.PerformanceMapper;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.PerformanceRepository;
import com.ems.repository.UserRepository;
import com.ems.notification.service.NotificationService;
import com.ems.service.interfaces.PerformanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceServiceImpl
        implements PerformanceService {

    private final PerformanceRepository performanceRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Override
    @PreAuthorize("hasAuthority('performance.create')")
    public PerformanceResponse createReview(
            PerformanceRequest request) {

        Employee employee = resolveEmployee(request.getEmployeeId(), request.getEmployeePublicId());

        PerformanceReview review = PerformanceReview.builder()
                .employee(employee)
                .reviewDate(request.getReviewDate())
                .reviewer(request.getReviewer())
                .rating(request.getRating())
                .comments(request.getComments())
                .goals(request.getGoals())
                .build();

        PerformanceReview saved =
                performanceRepository.save(review);

        // Addressed to the reviewed employee only.
        notificationService.create(
                employee.getId(),
                "Performance Review",
                "A new performance review has been added to your record.");

        return PerformanceMapper.toResponse(saved);
    }

    @Override
    @PreAuthorize("hasAuthority('performance.update')")
    public PerformanceResponse updateReview(
            Long id,
            PerformanceRequest request) {

        PerformanceReview review =
                performanceRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Performance review not found"));

        Employee employee = resolveEmployee(request.getEmployeeId(), request.getEmployeePublicId());

        review.setEmployee(employee);
        review.setReviewDate(request.getReviewDate());
        review.setReviewer(request.getReviewer());
        review.setRating(request.getRating());
        review.setComments(request.getComments());
        review.setGoals(request.getGoals());

        PerformanceReview updated =
                performanceRepository.save(review);

        return PerformanceMapper.toResponse(updated);
    }

    @Override
    @PreAuthorize("hasAuthority('performance.delete')")
    public void deleteReview(Long id) {

        PerformanceReview review =
                performanceRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Performance review not found"));

        performanceRepository.delete(review);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('performance.read')")
    public PerformanceResponse getReviewById(Long id) {

        PerformanceReview review =
                performanceRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Performance review not found"));

        return PerformanceMapper.toResponse(review);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('performance.read')")
    public Page<PerformanceResponse> getAllReviews(
            int page,
            int size) {

        Pageable pageable = PageRequest.of(page, size);

        return performanceRepository
                .findAll(pageable)
                .map(PerformanceMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('performance.read')")
    public Page<PerformanceResponse> getEmployeeReviews(
            Long employeeId,
            int page,
            int size) {

        Employee employee =
                employeeRepository.findById(employeeId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Employee not found"));

        Pageable pageable = PageRequest.of(page, size);

        return performanceRepository
                .findByEmployee(employee, pageable)
                .map(PerformanceMapper::toResponse);
    }


    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('performance.self.read')")
    public Page<PerformanceResponse> getOwnPerformanceReviews(int page, int size) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        Employee employee = userRepository.findByUsername(username)
                .map(com.ems.entity.User::getEmployee)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (employee == null) {
            throw new ResourceNotFoundException("No employee profile is linked to this account.");
        }
        Pageable pageable = PageRequest.of(page, size);
        return performanceRepository.findByEmployee(employee, pageable)
                .map(PerformanceMapper::toResponse);
    }

    @PreAuthorize("hasAuthority('performance.read')")
    public Page<PerformanceResponse> getEmployeeReviews(
            UUID employeePublicId, int page, int size) {
        Employee employee = employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
        Pageable pageable = PageRequest.of(page, size);
        return performanceRepository.findByEmployee(employee, pageable)
                .map(PerformanceMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('performance.read')")
    public PerformanceResponse getReviewByPublicId(java.util.UUID publicId) {
        PerformanceReview review = findReviewByPublicId(publicId);
        return PerformanceMapper.toResponse(review);
    }

    @Override
    @PreAuthorize("hasAuthority('performance.update')")
    public PerformanceResponse updateReviewByPublicId(
            java.util.UUID publicId, PerformanceRequest request) {
        return updateReview(findReviewByPublicId(publicId).getId(), request);
    }

    @Override
    @PreAuthorize("hasAuthority('performance.delete')")
    public void deleteReviewByPublicId(java.util.UUID publicId) {
        deleteReview(findReviewByPublicId(publicId).getId());
    }

    private PerformanceReview findReviewByPublicId(java.util.UUID publicId) {
        return performanceRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Performance review not found with public id: " + publicId));
    }

    private Employee resolveEmployee(Long employeeId, UUID employeePublicId) {
        if (employeeId != null && employeePublicId != null) {
            throw new IllegalArgumentException("Provide either employeeId or employeePublicId, not both.");
        }
        if (employeeId == null && employeePublicId == null) {
            throw new IllegalArgumentException("An employee identifier is required.");
        }
        if (employeeId != null) {
            return employeeRepository.findById(employeeId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Employee not found with id: " + employeeId));
        }
        return employeeRepository.findByPublicId(employeePublicId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Employee not found with public id: " + employeePublicId));
    }

}
