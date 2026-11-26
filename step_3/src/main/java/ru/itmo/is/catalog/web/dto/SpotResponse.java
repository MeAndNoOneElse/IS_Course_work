package ru.itmo.is.catalog.web.dto;

/** Пункт проката в ответе (PLAYBOOK §8.4, FR-CAT-1/2). */
public record SpotResponse(Long id, String address) {
}