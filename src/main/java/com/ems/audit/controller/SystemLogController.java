package com.ems.audit.controller;

import com.ems.dto.response.SystemLogResponse;
import com.ems.service.interfaces.SystemLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system-logs")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('audit.read')")
public class SystemLogController {

    private final SystemLogService systemLogService;

    @GetMapping
    public Page<SystemLogResponse> getLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return systemLogService.getLogs(page, size);
    }
}
