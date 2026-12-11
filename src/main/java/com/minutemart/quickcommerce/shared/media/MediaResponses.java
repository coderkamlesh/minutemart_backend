package com.minutemart.quickcommerce.shared.media;

import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

public final class MediaResponses {
    private MediaResponses() {}

    public static ResponseEntity<Resource> image(ImageDownload image) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(image.contentType()))
                .contentLength(image.sizeBytes())
                .body(new InputStreamResource(image.source()));
    }
}
