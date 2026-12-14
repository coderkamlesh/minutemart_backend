package com.minutemart.quickcommerce.shared.media;

import com.minutemart.quickcommerce.shared.config.MediaProperties;
import org.springframework.stereotype.Component;

/** Only public media owners should resolve their server-generated paths here. */
@Component
public final class MediaUrlResolver {
    private final String origin;

    public MediaUrlResolver(MediaProperties properties) {
        var cdn = properties.cdn();
        origin = cdn.enabled() ? "https://" + cdn.baseUrl().getRawAuthority() : "";
    }

    public String publicUrl(String url) {
        return url != null && url.startsWith("/") && !url.startsWith("//") ? origin + url : url;
    }

    /** Accept only the exact URL issued for the current attachment, never an arbitrary managed path. */
    public String normalizeUpdate(String supplied, String current) {
        if (supplied != null && supplied.trim().equals(publicUrl(current))) {
            return current;
        }
        return supplied;
    }
}
