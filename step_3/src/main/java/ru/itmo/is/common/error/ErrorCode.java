package ru.itmo.is.common.error;

import org.springframework.http.HttpStatus;

/**
 * Детерминированные коды ошибок API (REQ §3.2, PLAYBOOK §7.1).
 */
public enum ErrorCode {
    VALIDATION_ERROR(400),
    INVALID_CREDENTIALS(401),
    TOKEN_EXPIRED(401),
    REFRESH_TOKEN_INVALID(401),
    UNAUTHORIZED(401),
    FORBIDDEN(403),
    NOT_FOUND(404),
    EMAIL_TAKEN(409),
    ENTITY_IN_USE(409),
    BOOKING_CONFLICT(409),
    INVENTORY_NOT_AVAILABLE(409),
    INVENTORY_NOT_ON_SPOT(409),
    RENT_ALREADY_CLOSED(409),
    TRANSFER_INVALID_STATE(409),
    REPAIR_INVALID_STATE(409),
    INTERNAL_ERROR(500);

    private final int httpStatus;

    ErrorCode(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String title() {
        return HttpStatus.valueOf(httpStatus).getReasonPhrase();
    }
}