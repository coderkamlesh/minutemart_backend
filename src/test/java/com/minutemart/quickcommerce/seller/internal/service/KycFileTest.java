package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.shared.media.ImageSanitizer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Test;

class KycFileTest {
    @Test
    void detectsSupportedFilesFromBytesAndPreservesOriginalPdf() throws IOException {
        byte[] pdf = pdf(1, null);
        var result = KycFile.read(new ByteArrayInputStream(pdf));
        assertThat(result.contentType()).isEqualTo("application/pdf");
        assertThat(result.bytes()).isEqualTo(pdf);
        for (String format : new String[] {"png", "jpeg"}) {
            var output = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), format, output);
            assertThat(KycFile.read(new ByteArrayInputStream(output.toByteArray())).contentType())
                    .isEqualTo("image/" + format);
        }
    }

    @Test
    void rejectsMalformedOversizedAndOverlongDocuments() throws IOException {
        invalid("not a document".getBytes(StandardCharsets.US_ASCII));
        byte[] pdf = pdf(1, null);
        invalid(Arrays.copyOf(pdf, pdf.length / 2));
        invalid(pdf(21, null));
        assertThatThrownBy(() -> KycFile.read(new ByteArrayInputStream(new byte[ImageSanitizer.MAX_BYTES + 1])))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_DOCUMENT_TOO_LARGE));
    }

    @Test
    void rejectsEncryptedPdfsEvenWithAnEmptyUserPassword() throws IOException {
        for (String password : new String[] {"", "secret"}) {
            try (var document = new PDDocument(); var out = new ByteArrayOutputStream()) {
                document.addPage(new PDPage());
                document.protect(new StandardProtectionPolicy("owner", password, new AccessPermission()));
                document.save(out);
                invalid(out.toByteArray());
            }
        }
    }

    @Test
    void rejectsActiveContentAndEmbeddedFilesInsidePageDictionaries() throws IOException {
        invalid(pdf(1, "JavaScript"));
        invalid(pdf(1, "EmbeddedFile"));
    }

    private void invalid(byte[] data) {
        assertThatThrownBy(() -> KycFile.read(new ByteArrayInputStream(data)))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_DOCUMENT_INVALID));
    }

    private byte[] pdf(int pages, String action) throws IOException {
        try (var document = new PDDocument(); var out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) {
                var page = new PDPage();
                if (action != null) { page.getCOSObject().setName("S", action); }
                document.addPage(page);
            }
            document.save(out);
            return out.toByteArray();
        }
    }
}
