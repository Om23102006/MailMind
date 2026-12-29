package com.mailmind.backend.controller;

import com.mailmind.backend.dto.DashboardStatsDTO;
import com.mailmind.backend.security.AuthenticatedUser;
import com.mailmind.backend.security.CurrentUserProvider;
import com.mailmind.backend.service.DashboardService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final CurrentUserProvider currentUserProvider;

    public DashboardController(
            DashboardService dashboardService,
            CurrentUserProvider currentUserProvider
    ) {
        this.dashboardService = dashboardService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/stats")
    public ResponseEntity<DashboardStatsDTO> getStats(HttpServletRequest httpRequest) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(dashboardService.getStats(user.id()));
    }
}
