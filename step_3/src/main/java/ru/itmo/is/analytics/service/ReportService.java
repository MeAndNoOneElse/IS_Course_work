package ru.itmo.is.analytics.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.analytics.export.CsvReportWriter;
import ru.itmo.is.analytics.export.ReportFile;
import ru.itmo.is.analytics.export.XlsxReportWriter;
import ru.itmo.is.analytics.web.dto.FinancialReportResponse;
import ru.itmo.is.analytics.web.dto.InventoryReportResponse;
import ru.itmo.is.analytics.web.dto.InventoryReportRowResponse;
import ru.itmo.is.analytics.web.dto.ReportResponse;
import ru.itmo.is.common.api.ExportFormatApi;
import ru.itmo.is.common.api.ReportTypeApi;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** FR-ANL-4/5: generic reports and export (PLAYBOOK §14.8). */
@Service
public class ReportService {

    private static final List<String> FINANCIAL_COLUMNS = List.of("category", "amount");
    private static final List<String> INVENTORY_COLUMNS = List.of(
            "typeId", "typeName", "size", "total", "rented", "available",
            "needsRepair", "writtenOff", "utilizationPercent");

    private final AnalyticsService analyticsService;
    private final CsvReportWriter csvReportWriter;
    private final XlsxReportWriter xlsxReportWriter;
    private final DbClock dbClock;

    public ReportService(AnalyticsService analyticsService,
                         CsvReportWriter csvReportWriter,
                         XlsxReportWriter xlsxReportWriter,
                         DbClock dbClock) {
        this.analyticsService = analyticsService;
        this.csvReportWriter = csvReportWriter;
        this.xlsxReportWriter = xlsxReportWriter;
        this.dbClock = dbClock;
    }

    @Transactional(readOnly = true)
    public ReportResponse report(ReportTypeApi type, LocalDate from, LocalDate to,
                                 Long spotId, Long typeId) {
        if (type == null) {
            throw validationError("type", "Тип отчёта обязателен");
        }
        LocalDateTime generatedAt = dbClock.now();
        return switch (type) {
            case FINANCIAL -> financialReport(from, to, spotId, generatedAt);
            case INVENTORY -> inventoryReport(from, to, spotId, typeId, generatedAt);
        };
    }

    @Transactional(readOnly = true)
    public ReportFile export(ReportTypeApi type, ExportFormatApi format,
                             LocalDate from, LocalDate to, Long spotId) {
        if (format == null) {
            throw validationError("format", "Формат экспорта обязателен");
        }
        ReportResponse report = report(type, from, to, spotId, null);
        byte[] content = switch (format) {
            case CSV -> csvReportWriter.write(report);
            case XLSX -> xlsxReportWriter.write(report);
        };
        String extension = format == ExportFormatApi.CSV ? "csv" : "xlsx";
        String filename = "report-" + type.name() + "-" + report.from() + "-" + report.to()
                + "." + extension;
        String contentType = format == ExportFormatApi.CSV
                ? "text/csv;charset=UTF-8"
                : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        return new ReportFile(filename, contentType, content);
    }

    private ReportResponse financialReport(LocalDate from, LocalDate to, Long spotId,
                                           LocalDateTime generatedAt) {
        FinancialReportResponse report = analyticsService.financial(from, to, spotId);
        List<Map<String, Object>> rows = report.rows().stream()
                .map(row -> linkedMap(
                        "category", row.category(),
                        "amount", row.amount()))
                .toList();
        Map<String, Object> totals = linkedMap(
                "income", report.income(),
                "expenses", report.expenses(),
                "profit", report.profit());
        return new ReportResponse(ReportTypeApi.FINANCIAL, report.from(), report.to(),
                report.spotId(), generatedAt, FINANCIAL_COLUMNS, rows, totals);
    }

    private ReportResponse inventoryReport(LocalDate from, LocalDate to, Long spotId,
                                           Long typeId, LocalDateTime generatedAt) {
        InventoryReportResponse report = analyticsService.inventoryReport(from, to, spotId, typeId);
        List<Map<String, Object>> rows = report.rows().stream()
                .map(row -> linkedMap(
                        "typeId", row.typeId(),
                        "typeName", row.typeName(),
                        "size", row.size(),
                        "total", row.total(),
                        "rented", row.rented(),
                        "available", row.available(),
                        "needsRepair", row.needsRepair(),
                        "writtenOff", row.writtenOff(),
                        "utilizationPercent", row.utilizationPercent()))
                .toList();

        long total = report.rows().stream().mapToLong(InventoryReportRowResponse::total).sum();
        long rented = report.rows().stream().mapToLong(InventoryReportRowResponse::rented).sum();
        long available = report.rows().stream().mapToLong(InventoryReportRowResponse::available).sum();
        long needsRepair = report.rows().stream()
                .mapToLong(InventoryReportRowResponse::needsRepair).sum();
        long writtenOff = report.rows().stream()
                .mapToLong(InventoryReportRowResponse::writtenOff).sum();
        Map<String, Object> totals = linkedMap(
                "total", total,
                "rented", rented,
                "available", available,
                "needsRepair", needsRepair,
                "writtenOff", writtenOff,
                "utilizationPercent", utilization(rented, total));
        return new ReportResponse(ReportTypeApi.INVENTORY, report.from(), report.to(),
                report.spotId(), generatedAt, INVENTORY_COLUMNS, rows, totals);
    }

    private static Map<String, Object> linkedMap(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static BigDecimal utilization(long rented, long total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(rented)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }
}