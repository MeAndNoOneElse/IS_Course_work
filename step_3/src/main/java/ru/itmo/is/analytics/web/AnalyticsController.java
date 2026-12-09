package ru.itmo.is.analytics.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.analytics.export.ReportFile;
import ru.itmo.is.analytics.service.AnalyticsService;
import ru.itmo.is.analytics.service.ForecastService;
import ru.itmo.is.analytics.service.ForecastRefreshService;
import ru.itmo.is.analytics.service.ReportService;
import ru.itmo.is.analytics.service.PricingRecommendationService;
import ru.itmo.is.analytics.service.TransferAdviceService;
import ru.itmo.is.analytics.web.dto.DashboardResponse;
import ru.itmo.is.analytics.web.dto.FinancialReportResponse;
import ru.itmo.is.analytics.web.dto.ForecastItemResponse;
import ru.itmo.is.analytics.web.dto.InventoryReportResponse;
import ru.itmo.is.analytics.web.dto.PricingRecommendationResponse;
import ru.itmo.is.analytics.web.dto.ReportResponse;
import ru.itmo.is.analytics.web.dto.TransferAdviceResponse;
import ru.itmo.is.common.api.ExportFormatApi;
import ru.itmo.is.common.api.ReportTypeApi;

import java.time.LocalDate;
import java.util.List;

/** FR-ANL-1 ... FR-ANL-7 (P0 + P1, PLAYBOOK §9/M8, §14.8/M12 and §14.9/M13). */
@RestController
@Validated
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final ReportService reportService;
    private final ForecastService forecastService;
    private final TransferAdviceService transferAdviceService;
    private final ForecastRefreshService forecastRefreshService;
    private final PricingRecommendationService pricingRecommendationService;

    public AnalyticsController(AnalyticsService analyticsService,
                               ReportService reportService,
                               ForecastService forecastService,
                               TransferAdviceService transferAdviceService,
                               ForecastRefreshService forecastRefreshService,
                               PricingRecommendationService pricingRecommendationService) {
        this.analyticsService = analyticsService;
        this.reportService = reportService;
        this.forecastService = forecastService;
        this.transferAdviceService = transferAdviceService;
        this.forecastRefreshService = forecastRefreshService;
        this.pricingRecommendationService = pricingRecommendationService;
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

    @GetMapping("/analytics/forecast")
    @PreAuthorize("hasRole('MANAGER')")
    public List<ForecastItemResponse> forecast(
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "spotId", required = false) Long spotId,
            @RequestParam(name = "typeId", required = false) Long typeId,
            @RequestParam(name = "size", required = false) Float size) {
        return forecastService.forecast(from, to, spotId, typeId, size);
    }

    @GetMapping("/analytics/transfer-advice")
    @PreAuthorize("hasRole('MANAGER')")
    public List<TransferAdviceResponse> transferAdvice(
            @RequestParam(name = "horizonDays", defaultValue = "3")
            @Min(1) @Max(30) int horizonDays) {
        return transferAdviceService.transferAdvice(horizonDays);
    }

    @PostMapping("/analytics/forecast/refresh")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> refreshForecast() {
        forecastRefreshService.refresh();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/analytics/pricing-recommendation")
    @PreAuthorize("hasRole('MANAGER')")
    public PricingRecommendationResponse pricingRecommendation(
            @RequestParam(name = "spotId") long spotId,
            @RequestParam(name = "typeId") long typeId,
            @RequestParam(name = "size", required = false) @Positive Float size) {
        return pricingRecommendationService.recommend(spotId, typeId, size);
    }
}