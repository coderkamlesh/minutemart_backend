package com.minutemart.quickcommerce.shared.media;

import com.minutemart.quickcommerce.shared.config.MediaProperties;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

public final class MediaResponses {
    private MediaResponses() {}

    public static ResponseEntity<Resource> privateImage(ImageDownload image) {
        return image(image, CacheControl.noStore().cachePrivate());
    }

    public static ResponseEntity<Resource> publicImage(ImageDownload image, MediaProperties.Cache cache) {
        CacheControl policy = cache.browserTtl().isZero() && cache.sharedTtl().isZero()
                ? CacheControl.noStore()
                : CacheControl.maxAge(cache.browserTtl()).sMaxAge(cache.sharedTtl()).cachePublic();
        return image(image, policy);
    }

    private static ResponseEntity<Resource> image(ImageDownload image, CacheControl policy) {
        return ResponseEntity.ok()
                .cacheControl(policy)
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(image.contentType()))
                .contentLength(image.sizeBytes())
                .body(new InputStreamResource(image.source()));
    }
}
