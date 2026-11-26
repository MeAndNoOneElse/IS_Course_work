package ru.itmo.is.common.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

/** Токен аутентификации, который заполняет {@link JwtFilter} (M-12R). */
public class AppAuthenticationToken extends AbstractAuthenticationToken {

    private final AppPrincipal principal;

    public AppAuthenticationToken(AppPrincipal principal,
                                  Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.principal = principal;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return principal;
    }
}