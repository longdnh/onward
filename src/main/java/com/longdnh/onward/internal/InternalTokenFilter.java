package com.longdnh.onward.internal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Authenticates a calling service by the shared internal token. On a match the request carries the
 * {@code ROLE_INTERNAL_SERVICE} authority; otherwise it carries nothing and the chain's "authenticated"
 * rule rejects it with the usual 401 body. The comparison is constant-time so response timing leaks nothing
 * about how many leading bytes were right.
 */
public final class InternalTokenFilter extends OncePerRequestFilter {

    static final String ROLE = "ROLE_INTERNAL_SERVICE";
    private static final String BEARER_PREFIX = "Bearer ";

    private final byte[] expectedToken;

    public InternalTokenFilter(InternalProperties properties) {
        this.expectedToken = properties.isConfigured()
                ? properties.token().getBytes(StandardCharsets.UTF_8)
                : null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (expectedToken != null && matches(request.getHeader(HttpHeaders.AUTHORIZATION))) {
            var authentication = UsernamePasswordAuthenticationToken.authenticated(
                    "internal-service", null, List.of(new SimpleGrantedAuthority(ROLE)));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        chain.doFilter(request, response);
    }

    private boolean matches(String header) {
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return false;
        }
        byte[] presented = header.substring(BEARER_PREFIX.length()).trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedToken, presented);
    }
}
