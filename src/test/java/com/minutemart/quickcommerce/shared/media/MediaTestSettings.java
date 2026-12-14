package com.minutemart.quickcommerce.shared.media;

import com.minutemart.quickcommerce.shared.config.MediaProperties;
import java.net.URI;
import java.time.Duration;

public final class MediaTestSettings {
    private MediaTestSettings() {}

    public static final MediaProperties DIRECT = new MediaProperties(
            new MediaProperties.Cdn(false, null),
            new MediaProperties.Cache(Duration.ZERO, Duration.ZERO));

    public static final MediaProperties CDN = new MediaProperties(
            new MediaProperties.Cdn(true, URI.create("https://cdn.example.org/")),
            new MediaProperties.Cache(Duration.ofHours(1), Duration.ofHours(24)));
}
