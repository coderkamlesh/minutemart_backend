package com.minutemart.quickcommerce.shared.media;

import org.springframework.core.io.InputStreamSource;

/** Authorization precedes creation; the source rechecks ownership before opening. */
public record ImageDownload(String contentType, long sizeBytes, String sha256, InputStreamSource source) {}
