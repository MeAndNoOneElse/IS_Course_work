package ru.itmo.is.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.api.UserType;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.RestAuthenticationEntryPoint;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Декодирует access-JWT и заполняет {@link SecurityContext} (PLAYBOOK §6.4, M-12R).
 *
 * <p>Ошибки не прерывают цепочку (REQ A-5): причина записывается в атрибут запроса, а
 * {@link RestAuthenticationEntryPoint} отдаёт 401 только если запрос требует аутентификации.
 */
@Component
public class JwtFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtDecoder jwtDecoder;
    private final UserDirectory userDirectory;

    public JwtFilter(JwtDecoder jwtDecoder, UserDirectory userDirectory) {
        this.jwtDecoder = jwtDecoder;
        this.userDirectory = userDirectory;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            filterChain.doFilter(request, response);
            return;
        }

        String tokenValue = header.substring(BEARER_PREFIX.length()).trim();
        if (tokenValue.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            Jwt jwt = jwtDecoder.decode(tokenValue);
            Optional<AppPrincipal> principal = toPrincipal(jwt);
            if (principal.isEmpty() || !userDirectory.exists(principal.get().type(), principal.get().id())) {
                request.setAttribute(RestAuthenticationEntryPoint.AUTH_ERROR_ATTRIBUTE,
                        ErrorCode.UNAUTHORIZED);
            } else if (SecurityContextHolder.getContext().getAuthentication() == null) {
                AppPrincipal appPrincipal = principal.get();
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(new AppAuthenticationToken(
                        appPrincipal, authorities(appPrincipal.role())));
                SecurityContextHolder.setContext(context);
            }
        } catch (JwtValidationException exception) {
            request.setAttribute(RestAuthenticationEntryPoint.AUTH_ERROR_ATTRIBUTE,
                    isExpired(exception) ? ErrorCode.TOKEN_EXPIRED : ErrorCode.UNAUTHORIZED);
        } catch (JwtException | IllegalArgumentException exception) {
            request.setAttribute(RestAuthenticationEntryPoint.AUTH_ERROR_ATTRIBUTE,
                    ErrorCode.UNAUTHORIZED);
        }

        filterChain.doFilter(request, response);
    }

    private static Optional<AppPrincipal> toPrincipal(Jwt jwt) {
        try {
            String subject = jwt.getSubject();
            if (subject == null) {
                return Optional.empty();
            }
            int separator = subject.indexOf(':');
            if (separator <= 0 || separator == subject.length() - 1) {
                return Optional.empty();
            }
            UserType type = UserType.valueOf(subject.substring(0, separator));
            Long id = Long.valueOf(subject.substring(separator + 1));

            String typeClaim = jwt.getClaimAsString("type");
            if (typeClaim != null && !type.name().equals(typeClaim)) {
                return Optional.empty();
            }

            String roleClaim = jwt.getClaimAsString("role");
            if (roleClaim == null || roleClaim.isBlank()) {
                return Optional.empty();
            }
            UserRole role = UserRole.valueOf(roleClaim);

            String positionClaim = jwt.getClaimAsString("position");
            EmployeePositionApi position = positionClaim == null || positionClaim.isBlank()
                    ? null
                    : EmployeePositionApi.valueOf(positionClaim);

            Object spotClaim = jwt.getClaim("spotId");
            Long spotId = null;
            if (spotClaim instanceof Number number) {
                spotId = number.longValue();
            } else if (spotClaim != null && !spotClaim.toString().isBlank()) {
                spotId = Long.valueOf(spotClaim.toString());
            }

            return Optional.of(new AppPrincipal(id, type, null, role, position, spotId));
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
    }

    private static boolean isExpired(JwtValidationException exception) {
        String message = exception.getMessage();
        if (message != null && message.toLowerCase(Locale.ROOT).contains("expired")) {
            return true;
        }
        return exception.getErrors().stream()
                .map(org.springframework.security.oauth2.core.OAuth2Error::getDescription)
                .filter(description -> description != null)
                .anyMatch(description -> description.toLowerCase(Locale.ROOT).contains("expired"));
    }

    private static List<GrantedAuthority> authorities(UserRole role) {
        return switch (role) {
            case CLIENT -> List.of(new SimpleGrantedAuthority("ROLE_CLIENT"));
            case EMPLOYEE -> List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
            case MANAGER -> List.of(new SimpleGrantedAuthority("ROLE_MANAGER"),
                    new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
        };
    }
}