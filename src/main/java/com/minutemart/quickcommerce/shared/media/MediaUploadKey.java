package com.minutemart.quickcommerce.shared.media;

public final class MediaUploadKey {
    private MediaUploadKey() {}

    public static String normalize(String key) {
        if (key == null || key.isBlank() || key.trim().length() > 128) {
            throw MediaException.conflict();
        }
        return key.trim();
    }
}
