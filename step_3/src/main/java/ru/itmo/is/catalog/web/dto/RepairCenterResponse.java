package ru.itmo.is.catalog.web.dto;

/** Response item for GET /repair-centers (PLAYBOOK §14.4, FR-CAT-10). */
public record RepairCenterResponse(Long id, String address) {
}