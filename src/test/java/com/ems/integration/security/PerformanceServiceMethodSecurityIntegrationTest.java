package com.ems.integration.security;

import com.ems.TestcontainersConfiguration;
import com.ems.dto.request.PerformanceRequest;
import com.ems.exception.ResourceNotFoundException;
import com.ems.service.interfaces.PerformanceService;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verifies performance operations enforce authorities when called outside HTTP controllers. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PerformanceServiceMethodSecurityIntegrationTest {

    @Autowired
    private PerformanceService performanceService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void performanceReadsRequireReadAuthorityAtServiceBoundary() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> performanceService.getAllReviews(0, 10));

        authenticate("performance-reader", "performance.read");
        performanceService.getAllReviews(0, 10);
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.getReviewById(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.getReviewByPublicId(UUID.randomUUID()));
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.getEmployeeReviews(Long.MAX_VALUE, 0, 10));
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.getEmployeeReviews(UUID.randomUUID(), 0, 10));

        authenticate("performance-no-read", "performance.create");
        assertThrows(AccessDeniedException.class,
                () -> performanceService.getAllReviews(0, 10));
        assertThrows(AccessDeniedException.class,
                () -> performanceService.getReviewByPublicId(UUID.randomUUID()));
    }

    @Test
    @Transactional
    void performanceCreateUpdateAndDeleteRequireTheirSpecificAuthorities() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> performanceService.createReview(new PerformanceRequest()));

        authenticate("performance-reader", "performance.read");
        assertThrows(AccessDeniedException.class,
                () -> performanceService.createReview(new PerformanceRequest()));
        assertThrows(AccessDeniedException.class,
                () -> performanceService.updateReview(Long.MAX_VALUE, new PerformanceRequest()));
        assertThrows(AccessDeniedException.class,
                () -> performanceService.updateReviewByPublicId(UUID.randomUUID(), new PerformanceRequest()));
        assertThrows(AccessDeniedException.class,
                () -> performanceService.deleteReview(Long.MAX_VALUE));
        assertThrows(AccessDeniedException.class,
                () -> performanceService.deleteReviewByPublicId(UUID.randomUUID()));

        authenticate("performance-creator", "performance.create");
        assertThrows(IllegalArgumentException.class,
                () -> performanceService.createReview(new PerformanceRequest()));

        authenticate("performance-updater", "performance.update");
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.updateReview(Long.MAX_VALUE, new PerformanceRequest()));
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.updateReviewByPublicId(UUID.randomUUID(), new PerformanceRequest()));

        authenticate("performance-deleter", "performance.delete");
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.deleteReview(Long.MAX_VALUE));
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.deleteReviewByPublicId(UUID.randomUUID()));
    }

    @Test
    @Transactional
    void employeeSelfReadIsPrincipalBoundAndCannotSupplyAnotherEmployeeId() {
        authenticate("performance-self-reader", "performance.self.read");
        assertThrows(ResourceNotFoundException.class,
                () -> performanceService.getOwnPerformanceReviews("missing-performance-user", 0, 10));
        assertThrows(AccessDeniedException.class,
                () -> performanceService.getEmployeeReviews(Long.MAX_VALUE, 0, 10));

        authenticate("performance-staff-reader", "performance.read");
        assertThrows(AccessDeniedException.class,
                () -> performanceService.getOwnPerformanceReviews("missing-performance-user", 0, 10));
    }

    private void authenticate(String username, String... authorities) {
        var grantedAuthorities = java.util.Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "not-used", grantedAuthorities));
    }
}
