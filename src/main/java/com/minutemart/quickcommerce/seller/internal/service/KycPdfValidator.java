package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSObject;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.springframework.http.HttpStatus;

final class KycPdfValidator {
    private static final int MAX_PAGES = 20;
    private static final int MAX_REFERENCES = 100_000;
    private static final Set<String> FORBIDDEN = Set.of(
            "JS", "JavaScript", "EmbeddedFile", "EmbeddedFiles", "FileAttachment", "EF", "AF",
            "Launch", "RichMedia", "XFA", "GoToE", "SubmitForm", "ImportData");

    private KycPdfValidator() {}

    static void validate(byte[] bytes) {
        try (var input = new RandomAccessReadBuffer(bytes);
                var pdf = new PDFParser(input).parse(false)) {
            if (pdf.isEncrypted()) { throw invalid(); }
            inspect(pdf.getDocument().getTrailer());
            int pages = pdf.getNumberOfPages();
            if (pages < 1 || pages > MAX_PAGES) { throw invalid(); }
            int actual = 0;
            for (var page : pdf.getPages()) {
                if (++actual > MAX_PAGES) { throw invalid(); }
            }
            if (actual != pages) { throw invalid(); }
        } catch (SellerException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw invalid();
        }
    }

    // Inspect indirect objects and nested actions, including those outside the catalog name tree.
    private static void inspect(COSDictionary trailer) {
        Set<COSBase> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        var pending = new ArrayDeque<COSBase>();
        pending.add(trailer);
        int remaining = MAX_REFERENCES;
        while (!pending.isEmpty()) {
            COSBase value = pending.removeLast();
            if (!seen.add(value)) { continue; }
            if (value instanceof COSObject object) {
                COSBase target = object.getObject();
                if (target == null || --remaining < 0) { throw invalid(); }
                pending.add(target);
            } else if (value instanceof COSDictionary dictionary) {
                for (var entry : dictionary.entrySet()) {
                    if (--remaining < 0 || FORBIDDEN.contains(entry.getKey().getName())) { throw invalid(); }
                    pending.add(entry.getValue());
                }
            } else if (value instanceof COSArray array) {
                for (COSBase item : array) {
                    if (--remaining < 0) { throw invalid(); }
                    pending.add(item);
                }
            } else if (value instanceof COSName name && FORBIDDEN.contains(name.getName())) {
                throw invalid();
            }
        }
    }

    private static SellerException invalid() {
        return new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_DOCUMENT_INVALID);
    }
}
