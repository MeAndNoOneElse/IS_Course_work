package ru.itmo.is.analytics.web;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.analytics.export.ReportFile;
import ru.itmo.is.analytics.service.AnalyticsService;
import ru.itmo.is.analytics.service.ReportService;
import ru.itmo.is.analytics.web.dto.DashboardResponse;
import ru.itmo.is.analytics.web.dto.FinancialReportResponse;
import ru.itmo.is.analytics.web.dto.InventoryReportResponse;
import ru.itmo.is.analytics.web.dto.ReportResponse;
import ru.itmo.is.common.api.ExportFormatApi;
import ru.itmo.is.common.api.ReportTypeApi;

import java.time.LocalDate;

/** FR-ANL-1 ... FR-ANL-5 (P0 + P1, PLAYBOOK §9/M8 and §14.8/M12). */
@RestController
@Validated
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final ReportService reportService;

    public AnalyticsController(AnalyticsService analyticsService, ReportService reportService) {
        this.analyticsService = analyticsService;
        this.reportService = reportService;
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

    @GetMapping("/analytics/financial")
    @PreAuthorize("hasRole('MANAGER')")
    public FinancialReportResponse financial(
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "spotId", required = false) Long spotId) {
        return analyticsService.financial(from, to, spotId);
    }

    @GetMapping("/analytics/inventory")
    @PreAuthorize("hasRole('MANAGER')")
    public InventoryReportResponse inventory(
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "spotId", required = false) Long spotId,
            @RequestParam(name = "typeId", required = false) Long typeId) {
        return analyticsService.inventoryReport(from, to, spotId, typeId);
    }

    @GetMapping("/analytics/reports")
    @PreAuthorize("hasRole('MANAGER')")
    public ReportResponse reports(
            @RequestParam(name = "type") ReportTypeApi type,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "spotId", required = false) Long spotId,
            @RequestParam(name = "typeId", required = false) Long typeId) {
        return reportService.report(type, from, to, spotId, typeId);
    }

    @GetMapping("/analytics/reports/export")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<byte[]> export(
            @RequestParam(name = "type") ReportTypeApi type,
            @RequestParam(name = "format") ExportFormatApi format,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "spotId", required = false) Long spotId) {
        ReportFile file = reportService.export(type, format, from, to, spotId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.filename() + "\"")
                .body(file.content());
    }
}