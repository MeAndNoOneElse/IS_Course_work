package ru.itmo.is.m12;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.w3c.dom.Document;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-ANL-5, PLAYBOOK §14.8 (Export), §15 M12 (критерий 5), OI-P1-9, Module M12.
 *
 * <p>CSV: UTF-8 без BOM, `,`/CRLF, первая строка — columns, затем данные, пустая строка и
 * `TOTAL,<key>,<value>`; экранирование `,`/`"` кавычками. XLSX читается как ZIP + XML средствами
 * JDK (без POI), чтобы тест не зависел от резолва зависимости.
 */
class AnalyticsExportIT extends AbstractIntegrationTest {

    private static final String EXPORT = "/analytics/reports/export";
    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    @Autowired
    private DbClock dbClock;

    // Covers §14.8: CSV FINANCIAL — заголовки, данные, итоги, имя файла.
    @Test
    void csvExportContainsHeadersDataAndTotals() {
        LocalDate today = dbClock.now().toLocalDate();
        LocalDate from = today.minusDays(2);
        LocalDate to = today.plusDays(5);

        ResponseEntity<byte[]> response = export(manager(),
                "?type=FINANCIAL&format=CSV&from=" + from + "&to=" + to);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType()
                .isCompatibleWith(MediaType.parseMediaType("text/csv"))).isTrue();
        String disposition = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition).as("Content-Disposition с именем файла").isNotNull();
        assertThat(disposition).contains("attachment")
                .contains("report-FINANCIAL-" + from + "-" + to + ".csv");

        String csv = text(response);
        assertThat(csv).as("UTF-8 без BOM").doesNotStartWith("\uFEFF");

        String[] lines = csv.split("\r\n");
        assertThat(lines[0]).as("первая строка — columns").isEqualTo("category,amount");
        assertThat(lines[1]).isEqualTo("rent_income,3500.00");
        assertThat(lines[2]).isEqualTo("purchases,0.00");
        assertThat(lines[3]).isEqualTo("repairs,0.00");
        assertThat(csv)
                .as("блок итогов")
                .contains("TOTAL,income,3500.00")
                .contains("TOTAL,expenses,0.00")
                .contains("TOTAL,profit,3500.00");
    }

    // Covers §14.8: CSV INVENTORY — 9 колонок и итоги.
    @Test
    void csvInventoryHasAllColumnsAndTotals() {
        ResponseEntity<byte[]> response = export(manager(), "?type=INVENTORY&format=CSV");

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        String csv = text(response);
        String[] lines = csv.split("\r\n");
        assertThat(lines[0]).isEqualTo("typeId,typeName,size,total,rented,available,needsRepair,"
                + "writtenOff,utilizationPercent");
        assertThat(lines).hasSizeGreaterThanOrEqualTo(5);
        assertThat(csv).contains("TOTAL,total,6").contains("TOTAL,rented,2")
                .contains("TOTAL,utilizationPercent,33.33");
    }

    // Covers §14.8: экранирование `,` и `"` в CSV.
    @Test
    void csvEscapesSpecialCharacters() {
        long typeId = createInventoryType("Лыжи, \"горные\"");
        purchase(typeId, 160.0, 1L);

        String csv = text(export(manager(), "?type=INVENTORY&format=CSV"));

        assertThat(csv).as("поле с запятой и кавычками — в кавычках, внутренние \"\" удвоены")
                .contains("\"Лыжи, \"\"горные\"\"\"");
    }

    // Covers §14.8: XLSX FINANCIAL — ZIP с листом Report, заголовками, данными и TOTAL.
    @Test
    void xlsxFinancialIsReadableAsZip() throws Exception {
        LocalDate from = dbClock.now().toLocalDate().minusDays(2);
        LocalDate to = dbClock.now().toLocalDate().plusDays(5);

        ResponseEntity<byte[]> response = export(manager(),
                "?type=FINANCIAL&format=XLSX&from=" + from + "&to=" + to);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(XLSX))
                .as("Content-Type XLSX").isTrue();
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("report-FINANCIAL-" + from + "-" + to + ".xlsx");

        Map<String, String> entries = readZip(response.getBody());
        assertThat(entries).containsKey("xl/workbook.xml").containsKey("xl/worksheets/sheet1.xml");
        assertThat(entries.get("xl/workbook.xml")).as("лист Report").contains("name=\"Report\"");

        String sheetXml = entries.get("xl/worksheets/sheet1.xml");
        Document sheet = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(sheetXml.getBytes(StandardCharsets.UTF_8)));
        assertThat(sheet.getDocumentElement().getTagName()).isEqualTo("worksheet");
        assertThat(countOccurrences(sheetXml, "<row")).as("заголовок + 3 данные + итоги")
                .isGreaterThanOrEqualTo(5);

        String values = sheetXml + entries.getOrDefault("xl/sharedStrings.xml", "");
        assertThat(values)
                .as("заголовки, данные и итоги")
                .contains("category").contains("amount")
                .contains("rent_income").contains("purchases").contains("repairs")
                .contains("TOTAL").contains("income").contains("expenses").contains("profit");
    }

    // Covers §14.8: XLSX INVENTORY — колонки отчёта и итоги.
    @Test
    void xlsxInventoryContainsColumns() throws Exception {
        ResponseEntity<byte[]> response = export(manager(), "?type=INVENTORY&format=XLSX");

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType().isCompatibleWith(XLSX)).isTrue();

        Map<String, String> entries = readZip(response.getBody());
        String values = entries.get("xl/worksheets/sheet1.xml")
                + entries.getOrDefault("xl/sharedStrings.xml", "");

        assertThat(values).contains("typeName").contains("utilizationPercent")
                .contains("needsRepair").contains("TOTAL").contains("total");
    }

    // Covers §14.8: неизвестные type/format и from > to → 400 VALIDATION_ERROR.
    @Test
    void exportValidation() {
        LocalDate today = dbClock.now().toLocalDate();
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .get(EXPORT + "?type=FINANCIAL&format=PDF", 400), "format");
        ProblemAssertions.validationError(api().withToken(manager)
                .get(EXPORT + "?type=BOGUS&format=CSV", 400), "type");
        ProblemAssertions.validationError(api().withToken(manager)
                .get(EXPORT + "?format=CSV", 400), "type");
        ProblemAssertions.validationError(api().withToken(manager)
                .get(EXPORT + "?type=FINANCIAL", 400), "format");
        ProblemAssertions.validationError(api().withToken(manager)
                .get(EXPORT + "?type=FINANCIAL&format=CSV&from=" + today.plusDays(3) + "&to=" + today, 400),
                "from");
    }

    // Covers §6.1 / §14.8: экспорт доступен только MANAGER.
    @Test
    void exportIsManagerOnly() {
        String query = "?type=FINANCIAL&format=CSV";

        ProblemAssertions.problem(api().withToken(cashier()).get(EXPORT + query, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get(EXPORT + query, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get(EXPORT + query, 401), 401, "UNAUTHORIZED");
    }

    private ResponseEntity<byte[]> export(String token, String query) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(url(EXPORT + query), HttpMethod.GET,
                new HttpEntity<>(headers), byte[].class);
    }

    private static String text(ResponseEntity<byte[]> response) {
        assertThat(response.getBody()).isNotNull();
        return new String(response.getBody(), StandardCharsets.UTF_8);
    }

    private long createInventoryType(String name) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);

        return JsonBody.of(api().withToken(manager()).post("/inventory-types", body, 201))
                .longValue("$.id");
    }

    private void purchase(long typeId, double size, long spotId) {
        Map<String, Object> item = new HashMap<>();
        item.put("typeId", typeId);
        item.put("size", size);
        item.put("bookingPercent", 0.0);
        item.put("purchasePrice", 1000.0);
        item.put("source", "ExportSupplier");
        item.put("spotId", spotId);

        api().withToken(manager()).post("/inventory/purchases",
                Map.of("items", List.of(item)), 201);
    }

    private static Map<String, String> readZip(byte[] bytes) throws Exception {
        Map<String, String> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int read;
                while ((read = zip.read(chunk)) > 0) {
                    buffer.write(chunk, 0, read);
                }
                entries.put(entry.getName(), buffer.toString(StandardCharsets.UTF_8));
            }
        }
        return entries;
    }

    private static int countOccurrences(String text, String token) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0) {
            count++;
            index += token.length();
        }
        return count;
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}