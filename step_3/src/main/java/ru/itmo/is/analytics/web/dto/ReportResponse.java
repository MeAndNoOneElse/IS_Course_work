package ru.itmo.is.analytics.web.dto;

import ru.itmo.is.common.api.ReportTypeApi;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Generic report (PLAYBOOK §14.8, FR-ANL-4). */
public record ReportResponse(ReportTypeApi type, LocalDate from, LocalDate to, Long spotId,
                             LocalDateTime generatedAt, List<String> columns,
                             List<Map<String, Object>> rows, Map<String, Object> totals) {
}