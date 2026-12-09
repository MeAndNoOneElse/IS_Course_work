package ru.itmo.is.analytics.export;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import ru.itmo.is.analytics.web.dto.ReportResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

/** XLSX writer backed by Apache POI (PLAYBOOK §14.8 / §14.11, FR-ANL-5). */
@Component
public class XlsxReportWriter {

    public byte[] write(ReportResponse report) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Report");

            Row header = sheet.createRow(0);
            for (int column = 0; column < report.columns().size(); column++) {
                header.createCell(column).setCellValue(report.columns().get(column));
            }

            int rowIndex = 1;
            for (Map<String, Object> data : report.rows()) {
                Row row = sheet.createRow(rowIndex++);
                for (int column = 0; column < report.columns().size(); column++) {
                    writeCell(row.createCell(column), data.get(report.columns().get(column)));
                }
            }

            sheet.createRow(rowIndex++);
            for (Map.Entry<String, Object> total : report.totals().entrySet()) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue("TOTAL");
                row.createCell(1).setCellValue(total.getKey());
                writeCell(row.createCell(2), total.getValue());
            }

            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "Не удалось сформировать XLSX");
        }
    }

    private static void writeCell(Cell cell, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof Number number) {
            cell.setCellValue(number.doubleValue());
        } else {
            cell.setCellValue(String.valueOf(value));
        }
    }
}