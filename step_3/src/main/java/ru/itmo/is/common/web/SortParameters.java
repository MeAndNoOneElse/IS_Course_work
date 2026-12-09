package ru.itmo.is.common.web;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Arrays;
import java.util.List;

/**
 * Reads raw {@code sort} query values.
 *
 * <p>A bound {@code List<String>} cannot be used: Spring's StringToCollectionConverter
 * splits "size,desc" into two elements, which is indistinguishable from
 * {@code ?sort=size&sort=desc}. Commas are parsed by {@link SortWhitelist}.
 */
public final class SortParameters {

    private SortParameters() {
    }

    public static List<String> rawSortParameters(HttpServletRequest request) {
        String[] values = request.getParameterValues("sort");
        if (values == null) {
            return null;
        }
        return Arrays.asList(values);
    }
}