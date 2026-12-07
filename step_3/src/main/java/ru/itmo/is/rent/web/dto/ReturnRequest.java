package ru.itmo.is.rent.web.dto;

/**
 * Возврат аренды (PLAYBOOK §8.3).
 *
 * <p>fixes #16: {@code earlyReturn} (необязательное поле) пересчитывает сумму
 * по фактическому времени аренды, но не менее чем за 1 час.
 */
public record ReturnRequest(boolean damaged, String description, Boolean earlyReturn) {
}
