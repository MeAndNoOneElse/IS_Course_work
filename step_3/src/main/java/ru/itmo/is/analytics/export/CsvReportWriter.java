package ru.itmo.is.analytics.export;

import org.springframework.stereotype.Component;
import ru.itmo.is.analytics.web.dto.ReportResponse;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** RFC 4180 CSV writer (PLAYBOOK §14.8, FR-ANL-5). */
@Component
public class CsvReportWriter {

    private static final String CRLF = "\r\n";

    public byte[] write(ReportResponse report) {
        StringBuilder csv = new StringBuilder();
        appendRow(csv, report.columns().stream().map(CsvReportWriter::escape).toList());

        for (Map<String, Object> row : report.rows()) {
            appendRow(csv, report.columns().stream()
                    .map(column -> escape(format(row.get(column))))
                    .toList());
        }

        csv.append(CRLF);
        for (Map.Entry<String, Object> total : report.totals().entrySet()) {
            appendRow(csv, List.of("TOTAL", escape(total.getKey()),
                    escape(format(total.getValue()))));
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendRow(StringBuilder csv, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(values.get(i));
        }
        csv.append(CRLF);
    }

    private static String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        if (value instanceof Float number) {
            return number.toString();
        }
        return String.valueOf(value);
    }

    private static String escape(String value) {
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }
}