package com.minutemart.quickcommerce.identity.internal.config;

import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.response.CommonErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    private static final Set<String> COOKIE_AUTH_PATHS = Set.of(
            "/api/v1/identity/auth/refresh",
            "/api/v1/identity/auth/logout");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            SecurityProperties properties,
            CorsConfigurationSource corsConfigurationSource,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            JsonMapper jsonMapper) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .addFilterBefore(
                        new CookieAuthOriginFilter(Set.copyOf(properties.allowedOrigins()), jsonMapper),
                        UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                writeError(response, 401, CommonErrorCode.UNAUTHORIZED, jsonMapper))
                        .accessDeniedHandler((request, response, exception) ->
                                writeError(response, 403, CommonErrorCode.FORBIDDEN, jsonMapper)))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint((request, response, exception) ->
                                writeError(response, 401, CommonErrorCode.UNAUTHORIZED, jsonMapper))
                        .accessDeniedHandler((request, response, exception) ->
                                writeError(response, 403, CommonErrorCode.FORBIDDEN, jsonMapper)))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/identity/auth/otp/request",
                                "/api/v1/identity/auth/otp/verify",
                                "/api/v1/identity/auth/refresh",
                                "/api/v1/identity/auth/logout",
                                "/api/v1/customer/registration/complete").permitAll()
                        .anyRequest().authenticated());

        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowCredentials(true);

        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    private static void writeError(HttpServletResponse response, int status,
            CommonErrorCode code, JsonMapper jsonMapper) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write(jsonMapper.writeValueAsString(ApiResponse.failure(code)));
    }

    private static final class CookieAuthOriginFilter extends OncePerRequestFilter {

        private final Set<String> allowedOrigins;
        private final JsonMapper jsonMapper;

        private CookieAuthOriginFilter(Set<String> allowedOrigins, JsonMapper jsonMapper) {
            this.allowedOrigins = allowedOrigins;
            this.jsonMapper = jsonMapper;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                FilterChain filterChain) throws ServletException, IOException {
            if (HttpMethod.POST.matches(request.getMethod())
                    && COOKIE_AUTH_PATHS.contains(request.getRequestURI())) {
                String origin = request.getHeader(HttpHeaders.ORIGIN);
                if (origin == null || !allowedOrigins.contains(origin)) {
                    writeError(response, HttpServletResponse.SC_FORBIDDEN, CommonErrorCode.FORBIDDEN, jsonMapper);
                    return;
                }
            }
            filterChain.doFilter(request, response);
        }
    }
}
