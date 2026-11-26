package ru.itmo.is.support;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Проверки конверта ошибок RFC 7807 (PLAYBOOK §7.2, AC-CROSS-1, M-01).
 *
 * <p>Используется тестами M4 и далее, чтобы каждая проверка ошибки одновременно
 * фиксировала HTTP-статус, {@code Content-Type}, {@code code}, {@code status} в теле и
 * (для 400) наличие {@code errors[]} с путём к полю.
 */
public final class ProblemAssertions {

    public static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    private ProblemAssertions() {
    }

    /** Проверяет конверт ошибки; возвращает разобранное тело. */
    public static JsonBody problem(ResponseEntity<String> response, int expectedStatus, String expectedCode) {
        assertThat(response.getStatusCode().value())
                .as("HTTP-статус; тело ответа: %s", response.getBody())
                .isEqualTo(expectedStatus);
        assertThat(response.getHeaders().getContentType()).as("Content-Type ошибки").isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON))
                .as("AC-CROSS-1: application/problem+json")
                .isTrue();

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.type")).isEqualTo("about:blank");
        assertThat(body.text("$.code")).isEqualTo(expectedCode);
        assertThat(body.intValue("$.status")).as("status в теле = HTTP-статус (M-01)").isEqualTo(expectedStatus);
        assertThat(body.text("$.detail")).as("detail").isNotBlank();
        return body;
    }

    /** 400 VALIDATION_ERROR с {@code errors[]}, содержащим указанное поле. */
    public static JsonBody validationError(ResponseEntity<String> response, String expectedField) {
        JsonBody body = problem(response, 400, "VALIDATION_ERROR");
        assertThat(body.maps("$.errors")).as("errors[] присутствует для 400").isNotEmpty();
        var fields = body.maps("$.errors").stream()
                .map(item -> String.valueOf(item.get("field")))
                .toList();
        assertThat(fields)
                .as("errors[].field указывает на '%s'", expectedField)
                .anySatisfy(field -> assertThat(field).containsIgnoringCase(expectedField));
        return body;
    }

    /** 400 VALIDATION_ERROR без фиксации конкретного поля (например, неизвестный enum в теле). */
    public static JsonBody validationError(ResponseEntity<String> response) {
        return problem(response, 400, "VALIDATION_ERROR");
    }
}