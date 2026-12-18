package com.ems.report.controller;

import com.ems.dto.response.DashboardResponse;
import com.ems.service.interfaces.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardRestController {

    private final DashboardService dashboardService;

    @GetMapping
    @PreAuthorize("hasAuthority('reports.read')")
    public DashboardResponse getDashboardStatistics() {

        return dashboardService.getDashboardStatistics();
    }
}