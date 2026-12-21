package com.minutemart.quickcommerce.shared.media;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;

/** Prevents managed routes being smuggled into legacy external URL fields. */
public final class ExternalMediaUrl {
    private ExternalMediaUrl() {}

    public static boolean isCurrent(String supplied, String current, boolean managed) {
        return managed && supplied != null && Objects.equals(supplied.trim(), current);
    }

    public static void validateReplacement(String supplied, String current) {
        String normalized = supplied == null || supplied.isBlank() ? null : supplied.trim();
        if (!Objects.equals(normalized, current)) { validate(supplied); }
    }

    public static void validate(String value) {
        if (value == null || value.isBlank()) { return; }
        try {
            URI uri = URI.create(value.trim());
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null) {
                throw MediaException.invalidUrl();
            }
            String decoded = uri.getRawPath();
            if (decoded == null) { return; }
            for (int i = 0; i < 6; i++) {
                if (decoded.toLowerCase(Locale.ROOT).contains("_managed-media")) {
                    throw MediaException.invalidUrl();
                }
                // A decoded literal percent is valid in an external path. Only
                // continue while another well-formed percent escape is present.
                if (!hasEscapes(decoded)) { return; }
                String next = decodeEscapes(decoded);
                if (next.equals(decoded)) { break; }
                decoded = next;
            }
            if (decoded.toLowerCase(Locale.ROOT).contains("_managed-media")
                    || hasEscapes(decoded)) {
                throw MediaException.invalidUrl();
            }
        } catch (IllegalArgumentException ex) {
            throw MediaException.invalidUrl();
        }
    }

    private static boolean hasEscapes(String path) {
        for (int i = 0; i + 2 < path.length(); i++) {
            if (path.charAt(i) == '%' && Character.digit(path.charAt(i + 1), 16) >= 0
                    && Character.digit(path.charAt(i + 2), 16) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static String decodeEscapes(String path) {
        var result = new StringBuilder(path.length());
        for (int i = 0; i < path.length(); i++) {
            if (path.charAt(i) == '%' && i + 2 < path.length()) {
                int high = Character.digit(path.charAt(i + 1), 16);
                int low = Character.digit(path.charAt(i + 2), 16);
                if (high >= 0 && low >= 0) {
                    result.append((char) ((high << 4) + low));
                    i += 2;
                    continue;
                }
            }
            result.append(path.charAt(i));
        }
        return result.toString();
    }
}
