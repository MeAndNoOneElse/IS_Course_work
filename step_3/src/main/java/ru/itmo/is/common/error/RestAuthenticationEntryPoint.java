package ru.itmo.is.common.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;

/**
 * 401 в формате {@code application/problem+json}. Код берётся из атрибута запроса,
 * выставленного {@code JwtFilter} ({@code TOKEN_EXPIRED}/{@code UNAUTHORIZED}).
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    /** Имя атрибута, через который {@code JwtFilter} передаёт причину отказа. */
    public static final String AUTH_ERROR_ATTRIBUTE = "ru.itmo.is.authError";

    private final ProblemDetailsFactory problemDetailsFactory;
    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ProblemDetailsFactory problemDetailsFactory,
                                         ObjectMapper objectMapper) {
        this.problemDetailsFactory = problemDetailsFactory;
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        Object attribute = request.getAttribute(AUTH_ERROR_ATTRIBUTE);
        ErrorCode code = attribute instanceof ErrorCode errorCode ? errorCode : ErrorCode.UNAUTHORIZED;
        String detail = code == ErrorCode.TOKEN_EXPIRED
                ? "Срок действия токена истёк"
                : "Требуется аутентификация";

        ProblemDetail problem = problemDetailsFactory.create(code, detail, request, List.of());
        response.setStatus(code.httpStatus());
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
        response.flushBuffer();
    }
}