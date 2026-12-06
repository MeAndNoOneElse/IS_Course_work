package ru.itmo.is.catalog.web.dto;

/** Opponent response (PLAYBOOK §19.4, FR-CAT-14). */
public record OpponentResponse(Long id, String orgName, String address) {
}