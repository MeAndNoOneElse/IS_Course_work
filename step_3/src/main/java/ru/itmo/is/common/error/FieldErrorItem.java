package ru.itmo.is.common.error;

/** Элемент массива {@code errors[]} для ответов 400 (PLAYBOOK §8.1). */
public record FieldErrorItem(String field, String message) {
}