package com.minutemart.quickcommerce.shared.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class ExternalMediaUrlTest {

    @Test
    void acceptsBlankValuesAndAbsoluteHttpUrlsWithHosts() {
        ExternalMediaUrl.validate(null);
        ExternalMediaUrl.validate(" \t ");
        ExternalMediaUrl.validate("  https://cdn.example.test/media/product%20photo.png?size=large  ");
        ExternalMediaUrl.validate("http://localhost:8080/avatar.png");
    }

    @Test
    void acceptsEncodedLiteralPercentAndAllowsManagedMarkersOutsideThePath() {
        ExternalMediaUrl.validate("https://cdn.example.test/images/100%25-off.png");
        ExternalMediaUrl.validate("https://cdn.example.test/images/photo%25-%2520.png");
        ExternalMediaUrl.validate("https://cdn.example.test/image.png?next=%2F%255fmanaged-media%2Fimage.png");
        ExternalMediaUrl.validate("https://cdn.example.test/image.png#_managed-media");
    }

    @Test
    void rejectsManagedRouteMarkersEvenWhenCaseChangedOrNestedInEncoding() {
        for (String url : List.of(
                "https://cdn.example.test/_MANAGED-MEDIA/image.png",
                "https://cdn.example.test/%5Fmanaged%2Dmedia/image.png",
                "https://cdn.example.test/%255fmanaged%252dmedia/image.png")) {
            assertInvalidUrl(url);
        }
    }

    @Test
    void rejectsNestedManagedRoutesEvenWhenThePathDecodesToANewline() {
        assertInvalidUrl("https://cdn.example.test/%0A%255Fmanaged%252Dmedia/x");
        assertInvalidUrl("https://cdn.example.test/%250a%255fmanaged-media/x");
    }

    @Test
    void acceptsEncodedNewlineWhenThePathHasNoManagedRoute() {
        ExternalMediaUrl.validate("https://cdn.example.test/images/photo%0A%2520detail.png");
    }

    @Test
    void rejectsCredentialsNonHttpSchemesAndMissingHosts() {
        for (String url : List.of(
                "https://trusted.example.test@other.example.test/image.png",
                "https:/image.png",
                "//cdn.example.test/image.png",
                "file:///image.png",
                "https://cdn.example.test/bad%zz.png")) {
            assertInvalidUrl(url);
        }
    }

    @Test
    void onlyExactTrimmedCurrentManagedUrlCountsAsUnchanged() {
        String current = "/api/_managed-media/object-id";

        assertThat(ExternalMediaUrl.isCurrent("  " + current + "  ", current, true)).isTrue();
        assertThat(ExternalMediaUrl.isCurrent(current, current, false)).isFalse();
        assertThat(ExternalMediaUrl.isCurrent(null, current, true)).isFalse();
        assertThat(ExternalMediaUrl.isCurrent(current + "?changed=true", current, true)).isFalse();
    }

    @Test
    void preservesUnchangedLegacyUrlButValidatesNewAssignments() {
        String malformedLegacy = "https://cdn.example.test/legacy%zz.png";
        String replacement = "https://cdn.example.test/images/photo%25-%2520.png";

        ExternalMediaUrl.validateReplacement("  " + malformedLegacy + "  ", malformedLegacy);
        ExternalMediaUrl.validateReplacement(replacement, malformedLegacy);
        ExternalMediaUrl.validateReplacement(null, malformedLegacy);
        assertThatThrownBy(() -> ExternalMediaUrl.validateReplacement(malformedLegacy, replacement))
                .isInstanceOf(MediaException.class)
                .satisfies(ex -> assertThat(((MediaException) ex).getCode().name()).isEqualTo("INVALID_MEDIA_URL"));
        assertThatThrownBy(() -> ExternalMediaUrl.validateReplacement(
                "https://cdn.example.test/%255fmanaged%252dmedia/new.png", replacement))
                .isInstanceOf(MediaException.class)
                .satisfies(ex -> assertThat(((MediaException) ex).getCode().name()).isEqualTo("INVALID_MEDIA_URL"));
    }

    private static void assertInvalidUrl(String url) {
        assertThatThrownBy(() -> ExternalMediaUrl.validate(url))
                .isInstanceOf(MediaException.class)
                .satisfies(ex -> assertThat(((MediaException) ex).getCode().name()).isEqualTo("INVALID_MEDIA_URL"));
    }
}
