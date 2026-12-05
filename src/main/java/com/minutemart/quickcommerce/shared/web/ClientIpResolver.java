package com.minutemart.quickcommerce.shared.web;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIpResolver {

    private static final int MAX_IP_LENGTH = 45;

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        if (remoteAddr == null || remoteAddr.isBlank()) {
            return null;
        }
        return remoteAddr.length() <= MAX_IP_LENGTH ? remoteAddr : remoteAddr.substring(0, MAX_IP_LENGTH);
    }
}
