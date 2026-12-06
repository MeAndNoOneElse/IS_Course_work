package ru.itmo.is.common.web;

import org.springframework.data.domain.Sort;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Белый список сортировки (PLAYBOOK §8.1, M-01R, M-17).
 */
public record SortWhitelist(Map<String, String> propertyByParam, Sort defaultSort) {

    public static final SortWhitelist INVENTORY = new SortWhitelist(
            Map.of(
                    "id", "id",
                    "size", "size",
                    "state", "state",
                    "condition", "condition",
                    "wearPercent", "bookingPercent"),
            Sort.by("id").ascending());

    public static final SortWhitelist EMPLOYEE = new SortWhitelist(
            Map.of(
                    "id", "id",
                    "name", "name",
                    "email", "email",
                    "position", "position"),
            Sort.by("id").ascending());

    public Sort resolve(List<String> sortParams) {
        if (sortParams == null || sortParams.isEmpty()) {
            return defaultSort;
        }
        if (sortParams.size() > 1) {
            throw invalidSort("Допускается только один параметр sort");
        }
        String raw = sortParams.get(0);
        if (raw == null || raw.isBlank()) {
            throw invalidSort("Параметр sort не может быть пустым");
        }

        String[] parts = raw.split(",", -1);
        if (parts.length > 2) {
            throw invalidSort("Некорректный формат sort: " + raw);
        }
        String field = parts[0].trim();
        String mapped = propertyByParam.get(field);
        if (mapped == null) {
            throw invalidSort("Неизвестное поле сортировки: " + field);
        }
        if (parts.length == 1) {
            return Sort.by(Sort.Direction.ASC, mapped);
        }
        String direction = parts[1].trim().toLowerCase(Locale.ROOT);
        switch (direction) {
            case "asc" -> {
                return Sort.by(Sort.Direction.ASC, mapped);
            }
            case "desc" -> {
                return Sort.by(Sort.Direction.DESC, mapped);
            }
            default -> throw invalidSort("Неизвестное направление сортировки: " + parts[1].trim());
        }
    }

    private static ApiException invalidSort(String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Некорректный параметр sort",
                List.of(new FieldErrorItem("sort", message)));
    }
}