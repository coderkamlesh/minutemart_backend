package com.minutemart.quickcommerce.identity.internal.web;

import com.minutemart.quickcommerce.shared.response.CommonErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;

@RequiredArgsConstructor
public final class CookieAuthOriginFilter extends OncePerRequestFilter {

    private static final Set<String> COOKIE_AUTH_PATHS = Set.of(
            "/api/v1/identity/auth/refresh",
            "/api/v1/identity/auth/logout");

    private final Set<String> allowedOrigins;
    private final SecurityErrorWriter errorWriter;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (HttpMethod.POST.matches(request.getMethod())
                && COOKIE_AUTH_PATHS.contains(request.getRequestURI())) {
            String origin = request.getHeader(HttpHeaders.ORIGIN);
            if (origin == null || !allowedOrigins.contains(origin)) {
                errorWriter.write(response, HttpServletResponse.SC_FORBIDDEN, CommonErrorCode.FORBIDDEN);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
