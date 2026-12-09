package ru.itmo.is.common.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.List;

/**
 * Единая точка формирования ошибок RFC 7807 (PLAYBOOK §7.2, REQ §3.2).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private final ProblemDetailsFactory problemDetailsFactory;
    private final PlpgsqlExceptionTranslator plpgsqlExceptionTranslator;
    private final DbConstraintTranslator dbConstraintTranslator;

    public GlobalExceptionHandler(ProblemDetailsFactory problemDetailsFactory,
                                  PlpgsqlExceptionTranslator plpgsqlExceptionTranslator,
                                  DbConstraintTranslator dbConstraintTranslator) {
        this.problemDetailsFactory = problemDetailsFactory;
        this.plpgsqlExceptionTranslator = plpgsqlExceptionTranslator;
        this.dbConstraintTranslator = dbConstraintTranslator;
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApiException(ApiException exception,
                                                            HttpServletRequest request) {
        return build(exception.code(), exception.code().httpStatus(), exception.detail(),
                request, exception.errors());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        return build(ErrorCode.VALIDATION_ERROR, 400, "Тело запроса невалидно",
                request, fromBindingResult(exception.getBindingResult()));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleHandlerMethodValidation(
            HandlerMethodValidationException exception, HttpServletRequest request) {
        List<FieldErrorItem> errors = new ArrayList<>();
        for (ParameterValidationResult result : exception.getParameterValidationResults()) {
            String field = result.getMethodParameter().getParameterName();
            if (field == null || field.isBlank()) {
                field = "param";
            }
            for (MessageSourceResolvable resolvable : result.getResolvableErrors()) {
                errors.add(new FieldErrorItem(field, defaultMessage(resolvable)));
            }
        }
        return build(ErrorCode.VALIDATION_ERROR, 400, "Параметры запроса невалидны", request, errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            ConstraintViolationException exception, HttpServletRequest request) {
        List<FieldErrorItem> errors = new ArrayList<>();
        for (ConstraintViolation<?> violation : exception.getConstraintViolations()) {
            errors.add(new FieldErrorItem(violation.getPropertyPath().toString(), violation.getMessage()));
        }
        return build(ErrorCode.VALIDATION_ERROR, 400, "Параметры запроса невалидны", request, errors);
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<ProblemDetail> handleBindException(
            BindException exception, HttpServletRequest request) {
        return build(ErrorCode.VALIDATION_ERROR, 400, "Параметры запроса невалидны",
                request, fromBindingResult(exception.getBindingResult()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemDetail> handleMissingParameter(
            MissingServletRequestParameterException exception, HttpServletRequest request) {
        List<FieldErrorItem> errors = List.of(new FieldErrorItem(
                exception.getParameterName(),
                "Обязательный параметр '" + exception.getParameterName() + "' не задан"));
        return build(ErrorCode.VALIDATION_ERROR, 400, "Параметры запроса невалидны", request, errors);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        List<FieldErrorItem> errors = List.of(new FieldErrorItem(
                exception.getName(), "Некорректное значение параметра '" + exception.getName() + "'"));
        return build(ErrorCode.VALIDATION_ERROR, 400, "Параметры запроса невалидны", request, errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableBody(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        List<FieldErrorItem> errors = List.of(new FieldErrorItem("body", "Некорректное тело запроса"));
        return build(ErrorCode.VALIDATION_ERROR, 400, "Тело запроса невалидно", request, errors);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResource(
            NoResourceFoundException exception, HttpServletRequest request) {
        return build(ErrorCode.NOT_FOUND, 404, "Ресурс не найден", request, List.of());
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoHandler(
            NoHandlerFoundException exception, HttpServletRequest request) {
        return build(ErrorCode.NOT_FOUND, 404, "Ресурс не найден", request, List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(
            AccessDeniedException exception, HttpServletRequest request) {
        return build(ErrorCode.FORBIDDEN, 403, "Доступ запрещён", request, List.of());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(
            AuthenticationException exception, HttpServletRequest request) {
        return build(ErrorCode.UNAUTHORIZED, 401, "Требуется аутентификация", request, List.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(
            DataIntegrityViolationException exception, HttpServletRequest request) {
        ApiException translated = dbConstraintTranslator.translate(exception);
        return build(translated.code(), translated.code().httpStatus(), translated.detail(),
                request, translated.errors());
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDataAccess(
            DataAccessException exception, HttpServletRequest request) {
        ApiException translated = plpgsqlExceptionTranslator.translate(exception);
        return build(translated.code(), translated.code().httpStatus(), translated.detail(),
                request, translated.errors());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {
        return build(ErrorCode.VALIDATION_ERROR, 405, "HTTP-метод не поддерживается", request, List.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException exception, HttpServletRequest request) {
        return build(ErrorCode.VALIDATION_ERROR, 415, "Неподдерживаемый Content-Type", request, List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception, HttpServletRequest request) {
        return build(ErrorCode.INTERNAL_ERROR, 500, "Внутренняя ошибка сервера", request, List.of());
    }

    private ResponseEntity<ProblemDetail> build(ErrorCode code, int status, String detail,
                                                 HttpServletRequest request, List<FieldErrorItem> errors) {
        ProblemDetail problem = problemDetailsFactory.create(code, status, detail, request, errors);
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private static List<FieldErrorItem> fromBindingResult(BindingResult bindingResult) {
        List<FieldErrorItem> errors = new ArrayList<>();
        for (FieldError fieldError : bindingResult.getFieldErrors()) {
            errors.add(new FieldErrorItem(fieldError.getField(), defaultMessage(fieldError)));
        }
        for (ObjectError objectError : bindingResult.getGlobalErrors()) {
            errors.add(new FieldErrorItem(objectError.getObjectName(), defaultMessage(objectError)));
        }
        return errors;
    }

    private static String defaultMessage(MessageSourceResolvable resolvable) {
        String message = resolvable.getDefaultMessage();
        return message == null || message.isBlank() ? "Некорректное значение" : message;
    }
}