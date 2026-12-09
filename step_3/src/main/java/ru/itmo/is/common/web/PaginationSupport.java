package ru.itmo.is.common.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

/** Построение {@link Pageable} с валидируемыми page/size (REQ §3.1). */
public final class PaginationSupport {

    private PaginationSupport() {
    }

    public static Pageable pageable(int page, int size) {
        return PageRequest.of(page, size);
    }

    public static Pageable pageable(int page, int size, List<String> sort, SortWhitelist whitelist) {
        return PageRequest.of(page, size, whitelist.resolve(sort));
    }
}