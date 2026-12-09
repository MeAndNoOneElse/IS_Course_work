package ru.itmo.is.common.web;

import org.springframework.data.domain.Page;

import java.util.List;

/** Обёртка страницы API (REQ §3.1, PLAYBOOK §8.1). */
public record PageResponse<T>(List<T> content, int page, int size,
                              long totalElements, int totalPages) {

    public static <T> PageResponse<T> of(Page<T> source) {
        return new PageResponse<>(
                source.getContent(),
                source.getNumber(),
                source.getSize(),
                source.getTotalElements(),
                source.getTotalPages());
    }
}