package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.shared.media.ImageSanitizer;
import com.minutemart.quickcommerce.shared.media.MediaException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.springframework.http.HttpStatus;

record KycFile(byte[] bytes, String contentType, String sourceHash) {
    private static final byte[] PDF_HEADER = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    static KycFile read(InputStream input) throws IOException {
        byte[] source = input.readNBytes(ImageSanitizer.MAX_BYTES + 1);
        if (source.length > ImageSanitizer.MAX_BYTES) {
            throw new SellerException(HttpStatus.CONTENT_TOO_LARGE, SellerErrorCode.SELLER_DOCUMENT_TOO_LARGE);
        }
        if (source.length >= PDF_HEADER.length
                && Arrays.equals(source, 0, PDF_HEADER.length, PDF_HEADER, 0, PDF_HEADER.length)) {
            KycPdfValidator.validate(source);
            return new KycFile(source, "application/pdf", ImageSanitizer.sha256(source));
        }
        try {
            var image = ImageSanitizer.sanitize(new ByteArrayInputStream(source));
            return new KycFile(image.bytes(), image.contentType(), image.sourceSha256());
        } catch (MediaException ex) {
            if (ex.getStatus() == HttpStatus.CONTENT_TOO_LARGE) {
                throw new SellerException(HttpStatus.CONTENT_TOO_LARGE, SellerErrorCode.SELLER_DOCUMENT_TOO_LARGE);
            }
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_DOCUMENT_INVALID);
        }
    }

    String fingerprint(SellerDocumentUpload upload) {
        String metadata = sourceHash + ":" + upload.expiresAt() + ":"
                + (upload.documentNumber() == null ? "" : upload.documentNumber());
        return ImageSanitizer.sha256(metadata.getBytes(StandardCharsets.UTF_8));
    }
}
