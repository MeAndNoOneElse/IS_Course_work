package ru.itmo.is.support;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.ReadContext;

import java.util.List;
import java.util.Map;

/**
 * Тонкая обёртка над распарсенным JSON-телом ответа.
 *
 * <p>Парсинг — через {@code json-path} (входит в {@code spring-boot-starter-test}),
 * чтобы тесты не зависели от версии Jackson (Boot 4 приносит Jackson 3).
 * Отсутствующий путь не «молча» превращается в null: контракт §3.1 требует, чтобы
 * {@code null}-поля присутствовали в JSON, поэтому пропавшее поле — ошибка теста.
 */
public final class JsonBody {

    private final String raw;
    private final ReadContext context;

    private JsonBody(String raw, ReadContext context) {
        this.raw = raw;
        this.context = context;
    }

    public static JsonBody of(org.springframework.http.ResponseEntity<String> response) {
        return of(response.getBody());
    }

    public static JsonBody of(String raw) {
        if (raw == null || raw.isBlank()) {
            return new JsonBody(raw, null);
        }
        return new JsonBody(raw, JsonPath.parse(raw));
    }

    public String raw() {
        return raw;
    }

    public Object value(String path) {
        if (context == null) {
            throw new AssertionError("Тело ответа пустое, JSON по пути " + path + " недоступен");
        }
        try {
            return context.read(path);
        } catch (RuntimeException e) {
            throw new AssertionError("Нет узла JSON по пути " + path + " в теле: " + raw, e);
        }
    }

    public boolean exists(String path) {
        if (context == null) {
            return false;
        }
        try {
            context.read(path);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public String text(String path) {
        Object value = value(path);
        return value == null ? null : String.valueOf(value);
    }

    public Long longValue(String path) {
        Object value = value(path);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new AssertionError("Значение по пути " + path + " не является числом: " + value, e);
        }
    }

    public Integer intValue(String path) {
        Long value = longValue(path);
        return value == null ? null : value.intValue();
    }

    public Double doubleValue(String path) {
        Object value = value(path);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new AssertionError("Значение по пути " + path + " не является числом: " + value, e);
        }
    }

    public Boolean bool(String path) {
        Object value = value(path);
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }

    @SuppressWarnings("unchecked")
    public List<Object> list(String path) {
        Object value = value(path);
        if (!(value instanceof List<?> rows)) {
            throw new AssertionError("Значение по пути " + path + " не является массивом: " + value);
        }
        return (List<Object>) rows;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> maps(String path) {
        Object value = value(path);
        if (!(value instanceof List<?> rows)) {
            throw new AssertionError("Значение по пути " + path + " не является массивом: " + value);
        }
        for (Object row : rows) {
            if (!(row instanceof Map)) {
                throw new AssertionError("Элемент массива по пути " + path + " не объект: " + row);
            }
        }
        return (List<Map<String, Object>>) rows;
    }
}