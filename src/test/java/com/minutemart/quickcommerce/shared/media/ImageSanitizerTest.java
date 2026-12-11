package com.minutemart.quickcommerce.shared.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageSanitizerTest {

    @Test
    void identifiesRealJpegAndKeepsItsDimensions() throws IOException {
        byte[] source = encode("jpeg", 13, 7);

        var sanitized = ImageSanitizer.sanitize(new ByteArrayInputStream(source));
        var decoded = ImageIO.read(new ByteArrayInputStream(sanitized.bytes()));

        assertThat(sanitized.contentType()).isEqualTo("image/jpeg");
        assertThat(decoded).isNotNull();
        assertThat(decoded.getWidth()).isEqualTo(13);
        assertThat(decoded.getHeight()).isEqualTo(7);
    }

    @Test
    void stripsPngTextMetadataButHashesTheOriginalSource() throws Exception {
        byte[] clean = encode("png", 11, 9);
        String marker = "private-fixture-marker";
        byte[] annotated = insertPngText(clean, "Comment", marker);
        String sourceDigest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(annotated));
        assertThat(new String(annotated, StandardCharsets.ISO_8859_1).contains(marker)).isTrue();

        var sanitized = ImageSanitizer.sanitize(new ByteArrayInputStream(annotated));
        var sanitizedClean = ImageSanitizer.sanitize(new ByteArrayInputStream(clean));
        var decoded = ImageIO.read(new ByteArrayInputStream(sanitized.bytes()));

        assertThat(sanitized.contentType()).isEqualTo("image/png");
        assertThat(sanitized.sourceSha256()).isEqualTo(sourceDigest);
        assertThat(sanitized.sourceSha256().equals(sanitizedClean.sourceSha256())).isFalse();
        assertThat(Arrays.equals(sanitized.bytes(), sanitizedClean.bytes())).isTrue();
        assertThat(new String(sanitized.bytes(), StandardCharsets.ISO_8859_1).contains(marker)).isFalse();
        assertThat(decoded).isNotNull();
        assertThat(decoded.getRaster().getSample(10, 8, 0)).isEqualTo(0xA5);
    }

    @Test
    void rejectsEmptyUnsupportedAndTruncatedInputs() throws IOException {
        byte[] validPng = encode("png", 2, 2);
        for (byte[] invalid : List.of(
                new byte[0], encode("gif", 2, 2), Arrays.copyOf(validPng, 24))) {
            assertRejected(invalid, "INVALID_IMAGE");
        }
    }

    @Test
    void enforcesInputLimitAtFiveMebibytes() throws IOException {
        int fiveMebibytes = 5 * 1024 * 1024;
        byte[] validPng = encode("png", 2, 2);
        byte[] atLimit = Arrays.copyOf(validPng, fiveMebibytes);

        assertThat(ImageSanitizer.sanitize(new ByteArrayInputStream(atLimit)).contentType()).isEqualTo("image/png");
        assertRejected(Arrays.copyOf(atLimit, fiveMebibytes + 1), "IMAGE_TOO_LARGE");
    }

    @Test
    void rejectsExcessWidthHeightAndTotalPixelCount() throws IOException {
        assertThat(ImageSanitizer.sanitize(new ByteArrayInputStream(encode("png", 4096, 1))).contentType())
                .isEqualTo("image/png");
        assertThat(ImageSanitizer.sanitize(new ByteArrayInputStream(encode("png", 2000, 2000))).contentType())
                .isEqualTo("image/png");
        assertRejected(encode("png", 4097, 1), "INVALID_IMAGE");
        assertRejected(encode("png", 1, 4097), "INVALID_IMAGE");
        assertRejected(encode("png", 2001, 2000), "INVALID_IMAGE");
    }

    private static void assertRejected(byte[] source, String code) {
        assertThatThrownBy(() -> ImageSanitizer.sanitize(new ByteArrayInputStream(source)))
                .isInstanceOf(MediaException.class)
                .satisfies(ex -> assertThat(((MediaException) ex).getCode().name()).isEqualTo(code));
    }

    private static byte[] encode(String format, int width, int height) throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        image.getRaster().setSample(width - 1, height - 1, 0, 0xA5);
        var output = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, format, output)).isTrue();
        return output.toByteArray();
    }

    private static byte[] insertPngText(byte[] png, String keyword, String text) throws IOException {
        int afterHeader = 33; // Eight-byte PNG signature plus the complete IHDR chunk.
        byte[] type = "tEXt".getBytes(StandardCharsets.US_ASCII);
        byte[] payload = (keyword + '\0' + text).getBytes(StandardCharsets.ISO_8859_1);
        var crc = new CRC32();
        crc.update(type);
        crc.update(payload);

        var annotated = new ByteArrayOutputStream();
        try (var data = new DataOutputStream(annotated)) {
            data.write(png, 0, afterHeader);
            data.writeInt(payload.length);
            data.write(type);
            data.write(payload);
            data.writeInt((int) crc.getValue());
            data.write(png, afterHeader, png.length - afterHeader);
        }
        return annotated.toByteArray();
    }
}
