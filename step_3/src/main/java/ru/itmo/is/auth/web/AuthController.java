package ru.itmo.is.auth.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.auth.service.AuthService;
import ru.itmo.is.auth.web.dto.ClientRegisterRequest;
import ru.itmo.is.auth.web.dto.LoginRequest;
import ru.itmo.is.auth.web.dto.RefreshRequest;
import ru.itmo.is.auth.web.dto.TokenResponse;
import ru.itmo.is.auth.web.dto.UserResponse;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.CurrentUser;

/** FR-AUTH-1…FR-AUTH-5 (PLAYBOOK §8.2). */
@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/auth/client/register")
    public ResponseEntity<TokenResponse> registerClient(
            @Valid @RequestBody ClientRegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerClient(request));
    }

    @PostMapping("/auth/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/auth/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(@CurrentUser AppPrincipal principal,
                                       @Valid @RequestBody RefreshRequest request) {
        authService.logout(principal, request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/auth/me")
    public UserResponse me(@CurrentUser AppPrincipal principal) {
        return authService.currentUser(principal);
    }
}