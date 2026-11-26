package ru.itmo.is.analytics.web;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.analytics.service.AnalyticsService;
import ru.itmo.is.analytics.web.dto.DashboardResponse;

import java.time.LocalDate;

/** FR-ANL-1 (P0). */
@RestController
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics/dashboard")
    @PreAuthorize("hasRole('MANAGER')")
    public DashboardResponse dashboard(
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "spotId", required = false) Long spotId) {
        return analyticsService.dashboard(from, to, spotId);
    }
}