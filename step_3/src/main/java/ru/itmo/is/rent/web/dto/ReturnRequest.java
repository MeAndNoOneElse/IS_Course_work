package ru.itmo.is.rent.web.dto;

/** Возврат аренды (PLAYBOOK §8.3). */
public record ReturnRequest(boolean damaged, String description) {
}