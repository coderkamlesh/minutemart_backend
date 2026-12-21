package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.service.SellerDocumentStorage;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.InputStreamSource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

final class SellerDocumentResponses {
    private SellerDocumentResponses() {}

    static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }

    static ResponseEntity<Resource> attachment(SellerDocumentStorage.Download file) {
        return attachment(file.contentType(), file.sizeBytes(), file.source());
    }

    static ResponseEntity<Resource> attachment(String contentType, long sizeBytes, InputStreamSource source) {
        String extension = switch (contentType) {
            case "application/pdf" -> "pdf";
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> throw new IllegalStateException("Unexpected document content type.");
        };
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"document." + extension + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(contentType))
                .contentLength(sizeBytes)
                .body(new InputStreamResource(source));
    }
}
