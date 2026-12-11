package com.minutemart.quickcommerce.shared.media;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Decodes bounded raster images and re-encodes without client metadata. */
public final class ImageSanitizer {
    public static final int MAX_BYTES = 5 * 1024 * 1024;
    private ImageSanitizer() {}

    public record Image(byte[] bytes, String contentType, String sourceSha256) {}

    public static Image sanitize(InputStream input) throws IOException {
        byte[] source = input.readNBytes(MAX_BYTES + 1);
        if (source.length > MAX_BYTES) {
            throw MediaException.tooLarge();
        }
        if (source.length == 0) {
            throw MediaException.invalidImage();
        }
        try (var imageInput = new MemoryCacheImageInputStream(new ByteArrayInputStream(source))) {
            var readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw MediaException.invalidImage();
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw MediaException.invalidImage();
                }
                reader.setInput(imageInput, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 4096 || height > 4096
                        || (long) width * height > 4_000_000) {
                    throw MediaException.invalidImage();
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw MediaException.invalidImage();
                }
                var output = new LimitedOutput();
                if (!ImageIO.write(decoded, format, output)) {
                    throw MediaException.invalidImage();
                }
                return new Image(output.toByteArray(), "image/" + format, sha256(source));
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw MediaException.invalidImage();
        }
    }

    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable.", ex);
        }
    }

    private static final class LimitedOutput extends ByteArrayOutputStream {
        @Override
        public synchronized void write(int value) {
            if (count >= MAX_BYTES) { throw MediaException.tooLarge(); }
            super.write(value);
        }
        @Override
        public synchronized void write(byte[] bytes, int offset, int length) {
            if ((long) count + length > MAX_BYTES) { throw MediaException.tooLarge(); }
            super.write(bytes, offset, length);
        }
    }
}
