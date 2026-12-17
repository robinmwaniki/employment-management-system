package com.ems.service.interfaces;

import com.ems.dto.request.PerformanceRequest;
import com.ems.dto.response.PerformanceResponse;
import org.springframework.data.domain.Page;
import java.util.UUID;

public interface PerformanceService {

    PerformanceResponse createReview(PerformanceRequest request);

    PerformanceResponse updateReview(
            Long id,
            PerformanceRequest request);

    void deleteReview(Long id);

    PerformanceResponse getReviewById(Long id);

    Page<PerformanceResponse> getAllReviews(
            int page,
            int size);

    Page<PerformanceResponse> getOwnPerformanceReviews(String username, int page, int size);

    Page<PerformanceResponse> getEmployeeReviews(
            Long employeeId,
            int page,
            int size);

    Page<PerformanceResponse> getEmployeeReviews(
            UUID employeePublicId,
            int page,
            int size);
    PerformanceResponse getReviewByPublicId(UUID publicId);
    PerformanceResponse updateReviewByPublicId(UUID publicId, PerformanceRequest request);
    void deleteReviewByPublicId(UUID publicId);

}