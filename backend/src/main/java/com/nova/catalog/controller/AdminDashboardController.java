package com.nova.catalog.controller;

import com.nova.catalog.dto.AdminDashboardSummaryResponse;
import com.nova.catalog.service.AdminDashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/dashboard")
public class AdminDashboardController {
    private final AdminDashboardService dashboard;

    public AdminDashboardController(AdminDashboardService dashboard) { this.dashboard = dashboard; }

    @GetMapping("/summary")
    public AdminDashboardSummaryResponse summary() { return dashboard.summary(); }
}
