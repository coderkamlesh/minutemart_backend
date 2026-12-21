package com.minutemart.quickcommerce.shared.media;

import com.minutemart.quickcommerce.shared.exception.BusinessException;
import com.minutemart.quickcommerce.shared.response.ErrorCode;
import org.springframework.http.HttpStatus;

public final class MediaException extends BusinessException {
    private enum Code implements ErrorCode {
        INVALID_IMAGE("Only valid JPEG or PNG images within the image limits are accepted."),
        IMAGE_TOO_LARGE("Image exceeds the 5 MiB limit."),
        INVALID_MEDIA_URL("A managed media URL cannot be assigned as an external URL."),
        MEDIA_CONFLICT("The upload key or image slot is already in use."),
        MEDIA_NOT_FOUND("Image not found.");

        private final String message;
        Code(String message) { this.message = message; }
        public String message() { return message; }
    }

    private MediaException(HttpStatus status, Code code) { super(status, code); }
    public static MediaException invalidImage() { return new MediaException(HttpStatus.BAD_REQUEST, Code.INVALID_IMAGE); }
    public static MediaException tooLarge() { return new MediaException(HttpStatus.CONTENT_TOO_LARGE, Code.IMAGE_TOO_LARGE); }
    public static MediaException invalidUrl() { return new MediaException(HttpStatus.BAD_REQUEST, Code.INVALID_MEDIA_URL); }
    public static MediaException conflict() { return new MediaException(HttpStatus.CONFLICT, Code.MEDIA_CONFLICT); }
    public static MediaException notFound() { return new MediaException(HttpStatus.NOT_FOUND, Code.MEDIA_NOT_FOUND); }
}
