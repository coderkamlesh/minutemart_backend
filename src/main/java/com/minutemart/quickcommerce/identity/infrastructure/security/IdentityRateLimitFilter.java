package com.minutemart.quickcommerce.identity.infrastructure.security;

import com.minutemart.quickcommerce.identity.application.IdentityAuthProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limits unauthenticated identity requests per remote address and endpoint.
 *
 * <p>The window is an in-memory fixed window. It protects a single application instance; a
 * multi-instance deployment needs an edge or shared-store limiter in addition to this filter.
 * {@code getRemoteAddr()} is used deliberately so that an untrusted client cannot spoof its
 * address through headers. A trusted reverse proxy must pass the original address through.</p>
 */
@Component
public class IdentityRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int CLEANUP_THRESHOLD = 10_000;
    private static final Set<String> LIMITED_PATHS = Set.of(
            "/api/v1/auth/otp/challenges",
            "/api/v1/auth/otp/verify",
            "/api/v1/auth/password/login",
            "/api/v1/auth/sessions/refresh",
            "/api/v1/auth/invitations/accept"
    );

    @org.springframework.context.annotation.Bean
    static FilterRegistrationBean<IdentityRateLimitFilter> disableRateLimitContainerRegistration(
            IdentityRateLimitFilter filter
    ) {
        FilterRegistrationBean<IdentityRateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    private final IdentityAuthProperties properties;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public IdentityRateLimitFilter(IdentityAuthProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !LIMITED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!properties.isRateLimitEnabled() || properties.getRateLimitPerMinute() <= 0) {
            filterChain.doFilter(request, response);
            return;
        }

        long now = System.currentTimeMillis();
        long windowIndex = now / WINDOW_MILLIS;
        String client = request.getRemoteAddr() == null || request.getRemoteAddr().isBlank()
                ? "unknown"
                : request.getRemoteAddr();
        String key = client + "|" + request.getRequestURI();

        Window window = windows.compute(key, (ignored, current) ->
                current == null || current.index != windowIndex ? new Window(windowIndex) : current);

        if (window.increment() > properties.getRateLimitPerMinute()) {
            long retryAfterSeconds = Math.max(1L, (WINDOW_MILLIS - (now % WINDOW_MILLIS)) / 1000L);
            response.setHeader("Retry-After", Long.toString(retryAfterSeconds));
            writeProblem(response, request);
            return;
        }

        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.entrySet().removeIf(entry -> entry.getValue().index != windowIndex);
        }

        filterChain.doFilter(request, response);
    }

    private void writeProblem(HttpServletResponse response, HttpServletRequest request) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), Map.of(
                "type", "https://api.minutemart.com/problems/auth-rate-limit-exceeded",
                "title", "Too many authentication requests",
                "status", HttpStatus.TOO_MANY_REQUESTS.value(),
                "detail", "Too many authentication requests from this client. Try again later.",
                "code", "AUTH_RATE_LIMIT_EXCEEDED",
                "traceId", traceId(request)
        ));
    }

    private String traceId(HttpServletRequest request) {
        String supplied = request.getHeader("X-Trace-Id");
        return supplied == null || supplied.isBlank() ? UUID.randomUUID().toString() : supplied;
    }

    private static final class Window {

        private final long index;
        private int count;

        private Window(long index) {
            this.index = index;
        }

        private synchronized int increment() {
            return ++count;
        }
    }
}
