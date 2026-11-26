package ru.itmo.is.common.error;

import java.util.List;

/** Прикладная ошибка с детерминированным {@link ErrorCode} (PLAYBOOK §7.1). */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final String detail;
    private final List<FieldErrorItem> errors;

    public ApiException(ErrorCode code, String detail) {
        this(code, detail, List.of());
    }

    public ApiException(ErrorCode code, String detail, List<FieldErrorItem> errors) {
        super(detail);
        this.code = code;
        this.detail = detail;
        this.errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public ErrorCode code() {
        return code;
    }

    public String detail() {
        return detail;
    }

    public List<FieldErrorItem> errors() {
        return errors;
    }
}