package ru.itmo.is.employee.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.common.web.PaginationSupport;
import ru.itmo.is.common.web.SortParameters;
import ru.itmo.is.common.web.SortWhitelist;
import ru.itmo.is.employee.service.EmployeeService;
import ru.itmo.is.employee.web.dto.EmployeeCreateRequest;
import ru.itmo.is.employee.web.dto.EmployeeResponse;
import ru.itmo.is.employee.web.dto.EmployeeUpdateRequest;
import ru.itmo.is.employee.web.dto.ResetPasswordRequest;

/** FR-EMP-1 ... FR-EMP-6 (P0 + P1, PLAYBOOK §8 / §14.3). */
@RestController
@Validated
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @PostMapping("/employees")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<EmployeeResponse> create(
            @Valid @RequestBody EmployeeCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeService.create(request));
    }

    @GetMapping("/employees")
    @PreAuthorize("hasRole('MANAGER')")
    public PageResponse<EmployeeResponse> list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "position", required = false) EmployeePositionApi position,
            @RequestParam(name = "spotId", required = false) Long spotId,
            @RequestParam(name = "search", required = false) String search,
            HttpServletRequest request) {
        Pageable pageable = PaginationSupport.pageable(page, size,
                SortParameters.rawSortParameters(request), SortWhitelist.EMPLOYEE);
        return employeeService.list(position, spotId, search, pageable);
    }

    @GetMapping("/employees/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public EmployeeResponse get(@PathVariable("id") long id) {
        return employeeService.get(id);
    }

    @PatchMapping("/employees/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public EmployeeResponse update(@PathVariable("id") long id,
                                   @RequestBody EmployeeUpdateRequest request) {
        return employeeService.update(id, request);
    }

    @DeleteMapping("/employees/{id}")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        employeeService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/employees/{id}/reset-password")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> resetPassword(@PathVariable("id") long id,
                                              @Valid @RequestBody ResetPasswordRequest request) {
        employeeService.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }
}