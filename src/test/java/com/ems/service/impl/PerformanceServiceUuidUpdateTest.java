package com.ems.service.impl;

import com.ems.dto.request.PerformanceRequest;
import com.ems.entity.Employee;
import com.ems.entity.PerformanceReview;
import com.ems.repository.EmployeeRepository;
import com.ems.repository.PerformanceRepository;
import com.ems.service.interfaces.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PerformanceServiceUuidUpdateTest {

    @Mock private PerformanceRepository performanceRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private NotificationService notificationService;

    @InjectMocks private PerformanceServiceImpl service;

    @Test
    void updateReviewResolvesEmployeeByPublicUuid() {
        UUID employeePublicId = UUID.randomUUID();
        Employee employee = Employee.builder()
                .id(15L)
                .firstName("Brian")
                .lastName("Kamau")
                .build();
        PerformanceReview review = PerformanceReview.builder()
                .id(4L)
                .employee(Employee.builder().id(3L).firstName("Old").lastName("Employee").build())
                .reviewDate(LocalDate.of(2026, 1, 1))
                .reviewer("Manager")
                .rating(3)
                .build();
        PerformanceRequest request = new PerformanceRequest();
        request.setEmployeePublicId(employeePublicId);
        request.setReviewDate(LocalDate.of(2026, 12, 1));
        request.setReviewer("HR");
        request.setRating(5);
        request.setComments("Updated");
        request.setGoals("Complete training");

        when(performanceRepository.findById(4L)).thenReturn(Optional.of(review));
        when(employeeRepository.findByPublicId(employeePublicId)).thenReturn(Optional.of(employee));
        when(performanceRepository.save(review)).thenReturn(review);

        var response = service.updateReview(4L, request);

        assertEquals(15L, response.getEmployeeId());
        assertEquals(employeePublicId, response.getEmployeePublicId());
        verify(employeeRepository).findByPublicId(employeePublicId);
        verify(employeeRepository, never()).findById(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void updateReviewRejectsAmbiguousEmployeeIdentifiers() {
        PerformanceReview review = PerformanceReview.builder()
                .id(4L)
                .employee(Employee.builder().id(3L).firstName("Old").lastName("Employee").build())
                .build();
        PerformanceRequest request = new PerformanceRequest();
        request.setEmployeeId(15L);
        request.setEmployeePublicId(UUID.randomUUID());
        when(performanceRepository.findById(4L)).thenReturn(Optional.of(review));

        assertThrows(IllegalArgumentException.class, () -> service.updateReview(4L, request));
        verify(employeeRepository, never()).findById(org.mockito.ArgumentMatchers.any());
        verify(employeeRepository, never()).findByPublicId(org.mockito.ArgumentMatchers.any());
    }
}
