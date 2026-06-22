package com.company.boilerplate.config.web;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Allows service-to-service calls to bypass JWT by presenting an {@code X-Internal-Token} header.
 *
 * <p>When the header value matches {@code app.security.internal-api-key}, an {@code ROLE_INTERNAL}
 * authority is placed in the SecurityContext — the request is considered authenticated and the JWT
 * resource server filter is skipped entirely.
 *
 * <p>When the header is absent the filter does nothing; JWT validation handles the request as
 * normal. When the header is present but incorrect the request is rejected immediately with 401.
 */
public class InternalApiKeyFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Internal-Token";
    private static final String PRINCIPAL = "internal-service";

    private final String expectedKey;

    /**
     * Creates the filter.
     *
     * @param expectedKey value from {@code app.security.internal-api-key}; empty string disables
     *     internal key auth entirely (header is ignored, requests fall through to JWT)
     */
    public InternalApiKeyFilter(String expectedKey) {
        this.expectedKey = expectedKey;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String provided = request.getHeader(HEADER);

        if (provided == null) {
            // No internal key header — let JWT filter handle this request
            chain.doFilter(request, response);
            return;
        }

        if (!expectedKey.isEmpty() && expectedKey.equals(provided)) {
            var auth = new UsernamePasswordAuthenticationToken(
                    PRINCIPAL, null, List.of(new SimpleGrantedAuthority("ROLE_INTERNAL")));
            SecurityContextHolder.getContext().setAuthentication(auth);
            chain.doFilter(request, response);
        } else {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter()
                    .write("{\"success\":false,\"errorCode\":\"UNAUTHORIZED\","
                            + "\"message\":\"Missing or invalid internal API key\"}");
        }
    }
}
