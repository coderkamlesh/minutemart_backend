package com.minutemart.quickcommerce.identity.internal.web;

import com.minutemart.quickcommerce.identity.internal.config.SecurityProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
class RefreshCookieReader {

    private final String cookieName;

    RefreshCookieReader(SecurityProperties properties) {
        this.cookieName = properties.refreshCookie().name();
    }

    String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
