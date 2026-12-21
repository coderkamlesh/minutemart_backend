package com.minutemart.quickcommerce.shared.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.shared.config.MediaProperties;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class MediaDeliveryTest {
    private static final String PATH = "/api/v1/catalog/_managed-media/brands/12/34";

    @Test
    void resolvesOnlyPublicPathsAndPreservesExternalUrls() {
        var direct = new MediaUrlResolver(MediaTestSettings.DIRECT);
        var cdn = new MediaUrlResolver(MediaTestSettings.CDN);
        assertThat(direct.publicUrl(PATH)).isEqualTo(PATH);
        assertThat(cdn.publicUrl(PATH)).isEqualTo("https://cdn.example.org" + PATH);
        assertThat(cdn.publicUrl(null)).isNull();
        String external = "https://images.example.org/logo.png";
        assertThat(cdn.publicUrl(external)).isEqualTo(external);
    }

    @Test
    void differentOriginOrAttachmentCannotBeEchoedAsCurrent() {
        var cdn = new MediaUrlResolver(MediaTestSettings.CDN);
        for (String url : new String[] {"https://other.example.org" + PATH, cdn.publicUrl(PATH + "5")}) {
            assertThatThrownBy(() -> ExternalMediaUrl.validateReplacement(cdn.normalizeUpdate(url, PATH), PATH))
                    .isInstanceOf(MediaException.class);
        }
    }

    @Test
    void privateImagesNeverPermitSharedCaching() {
        var download = new ImageDownload("image/png", 0, "hash", InputStream::nullInputStream);
        assertThat(MediaResponses.privateImage(download).getHeaders().getCacheControl())
                .contains("private", "no-store");
    }

    @Test
    void validatesCdnOriginAndCacheDurations() {
        assertThat(MediaTestSettings.DIRECT.cdn().isOriginValid()).isTrue();
        assertThat(MediaTestSettings.CDN.cdn().isOriginValid()).isTrue();
        assertThat(new MediaProperties.Cdn(true, null).isOriginValid()).isFalse();
        for (String url : new String[] {"http://cdn.example.org", "https://user@cdn.example.org",
                "https://cdn.example.org/path", "https://cdn.example.org?param=value"}) {
            assertThat(new MediaProperties.Cdn(true, URI.create(url)).isOriginValid()).isFalse();
        }
        assertThat(new MediaProperties.Cache(Duration.ZERO, Duration.ofSeconds(-1)).isDurationValid()).isFalse();
    }
}
