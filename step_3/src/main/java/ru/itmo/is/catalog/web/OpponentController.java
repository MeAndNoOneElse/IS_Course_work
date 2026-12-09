package ru.itmo.is.catalog.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.catalog.service.OpponentService;
import ru.itmo.is.catalog.web.dto.OpponentPriceRequest;
import ru.itmo.is.catalog.web.dto.OpponentPriceResponse;
import ru.itmo.is.catalog.web.dto.OpponentRequest;
import ru.itmo.is.catalog.web.dto.OpponentResponse;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.error.ProblemDetailsFactory;

import java.util.ArrayList;
import java.util.List;

/** FR-CAT-14 ... FR-CAT-19 (PLAYBOOK §19.4). */
@RestController
@Validated
public class OpponentController {

    private final OpponentService opponentService;
    private final ProblemDetailsFactory problemDetailsFactory;

    public OpponentController(OpponentService opponentService,
                              ProblemDetailsFactory problemDetailsFactory) {
        this.opponentService = opponentService;
        this.problemDetailsFactory = problemDetailsFactory;
    }

    @GetMapping("/opponents")
    @PreAuthorize("hasRole('MANAGER')")
    public List<OpponentResponse> list() {
        return opponentService.list();
    }

    @PostMapping("/opponents")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<OpponentResponse> create(@Valid @RequestBody OpponentRequest request) {
        return ResponseEntity.status(201).body(opponentService.create(request));
    }

    @PatchMapping("/opponents/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public OpponentResponse update(@PathVariable("id") long id,
                                   @Valid @RequestBody OpponentRequest request) {
        return opponentService.update(id, request);
    }

    @DeleteMapping("/opponents/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        opponentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/opponents/{id}/prices")
    @PreAuthorize("hasRole('MANAGER')")
    public List<OpponentPriceResponse> listPrices(@PathVariable("id") long id) {
        return opponentService.listPrices(id);
    }

    @PutMapping("/opponents/{id}/prices")
    @PreAuthorize("hasRole('MANAGER')")
    public List<OpponentPriceResponse> replacePrices(
            @PathVariable("id") long id,
            @Valid @RequestBody List<@Valid OpponentPriceRequest> items) {
        return opponentService.replacePrices(id, items);
    }

    /**
     * Top-level list validation produces fields like {@code [0].amount}; the
     * contract requires {@code items[0].amount}. Remap only list-element paths.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<FieldErrorItem> errors = new ArrayList<>();
        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            errors.add(new FieldErrorItem(remapField(fieldError.getField()),
                    fieldError.getDefaultMessage()));
        }
        for (ObjectError objectError : exception.getBindingResult().getGlobalErrors()) {
            errors.add(new FieldErrorItem(objectError.getObjectName(),
                    objectError.getDefaultMessage()));
        }
        ProblemDetail problem = problemDetailsFactory.create(ErrorCode.VALIDATION_ERROR, 400,
                "Тело запроса невалидно", request, errors);
        return ResponseEntity.status(400)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private static String remapField(String field) {
        if (field == null || field.isBlank()) {
            return "items";
        }
        return field.startsWith("[") ? "items" + field : field;
    }
}