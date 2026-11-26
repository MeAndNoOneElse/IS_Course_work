package ru.itmo.is.common.error;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;

/**
 * Строит RFC 7807 {@link ProblemDetail} (PLAYBOOK §7.2).
 */
@Component
public class ProblemDetailsFactory {

    private static final String TYPE = "about:blank";

    public ProblemDetail create(ErrorCode code, String detail, HttpServletRequest request,
                                List<FieldErrorItem> errors) {
        return create(code, code.httpStatus(), detail, request, errors);
    }

    /**
     * Для случаев, когда HTTP-статус не совпадает с «базей» кода (405/415, M-01, D-27):
     * {@code status} в теле обязан совпадать с фактическим HTTP-статусом.
     */
    public ProblemDetail create(ErrorCode code, int httpStatus, String detail,
                                HttpServletRequest request, List<FieldErrorItem> errors) {
        HttpStatus status = HttpStatus.valueOf(httpStatus);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(TYPE));
        problem.setTitle(status.getReasonPhrase());
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("code", code.name());
        if (httpStatus == 400 && errors != null) {
            problem.setProperty("errors", errors);
        }
        return problem;
    }
}