package com.minutemart.quickcommerce.catalog.internal.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.catalog.internal.dto.AddSkuImageRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.BrandResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.CategoryResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuImageResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.UploadSkuImageRequest;
import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogAdminService;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogMediaService;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogMediaTransactions;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.shared.config.MediaProperties;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
import com.minutemart.quickcommerce.shared.media.ImageDownload;
import com.minutemart.quickcommerce.shared.media.MediaException;
import com.minutemart.quickcommerce.shared.media.MediaTestSettings;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = {CatalogMediaAdminController.class, CatalogMediaStorefrontController.class,
        CatalogAdminController.class})
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(MediaProperties.class)
@ActiveProfiles("dev")
class CatalogMediaWebTests {

    private static final String ADMIN = "/api/v1/admin/catalog";
    private static final String MANAGED = "/api/v1/catalog/_managed-media";
    private static final String SKU_UPLOAD = ADMIN + "/skus/{ownerId}/images";
    private static final String SKU_DELETE = SKU_UPLOAD + "/{mediaId}";
    private static final String CATEGORY_WRITE = ADMIN + "/categories/{ownerId}/image";
    private static final String BRAND_WRITE = ADMIN + "/brands/{ownerId}/logo";
    private static final String KEY = "upload-key";
    private static final String SHA256 = "a".repeat(64);
    private static final byte[] IMAGE_BYTES = {(byte) 0x89, 0x50, 0x4e, 0x47};
    private static final String SKU_METADATA = """
            {"idempotencyKey":"upload-key","altText":"Front","displayOrder":2,"isPrimary":true}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogMediaService media;

    @MockitoBean
    private CatalogMediaTransactions transactions;

    @MockitoBean
    private CatalogAdminService catalogAdmin;

    private final UUID ownerId = UUID.randomUUID();
    private final UUID mediaId = UUID.randomUUID();

    @Test
    void adminUploadsSkuImageWithJsonMetadataAndReceivesPublicUrl() throws Exception {
        var request = new UploadSkuImageRequest(KEY, "Front", 2, true);
        var attachment = new MediaAttachment(MediaOwnerType.SKU, ownerId, UUID.randomUUID(),
                KEY, SHA256, "Front", 2, true, Instant.now());
        attachment.publish(mediaId);
        when(media.upload(eq(MediaOwnerType.SKU), eq(ownerId), eq(KEY), any(InputStream.class), eq(request)))
                .thenAnswer(invocation -> {
                    InputStream uploaded = invocation.getArgument(3);
                    assertThat(uploaded.readAllBytes()).containsExactly(IMAGE_BYTES);
                    return attachment;
                });
        String url = storefrontUrl(MediaOwnerType.SKU);
        when(transactions.imageResponse(ownerId, mediaId))
                .thenReturn(new SkuImageResponse(mediaId, url, "Front", 2, true));

        mockMvc.perform(multipart(SKU_UPLOAD, ownerId).file(file()).file(metadata(SKU_METADATA)).with(role("ADMIN")))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.id").value(mediaId.toString()))
                .andExpect(jsonPath("$.data.imageUrl").value(url))
                .andExpect(jsonPath("$.data.altText").value("Front"))
                .andExpect(jsonPath("$.data.displayOrder").value(2))
                .andExpect(jsonPath("$.data.isPrimary").value(true));
        verifyNoInteractions(catalogAdmin);
    }

    @Test
    void adminCanStillCreateExternalSkuImageUsingJsonOnTheSameRoute() throws Exception {
        String url = "https://cdn.example/milk.png";
        when(catalogAdmin.addSkuImage(ownerId, new AddSkuImageRequest(url, "Front", 2, true)))
                .thenReturn(new SkuImageResponse(mediaId, url, "Front", 2, true));

        mockMvc.perform(post(SKU_UPLOAD, ownerId).with(role("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"imageUrl":"https://cdn.example/milk.png","altText":"Front","displayOrder":2,"isPrimary":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.imageUrl").value(url));
        verifyNoInteractions(media, transactions);
    }

    @Test
    void skuUploadRejectsInvalidJsonPartMetadataBeforeInvokingMediaService() throws Exception {
        mockMvc.perform(multipart(SKU_UPLOAD, ownerId).file(file())
                        .file(metadata("""
                                {"idempotencyKey":" ","displayOrder":-1}
                                """))
                        .with(role("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verifyNoInteractions(media, transactions, catalogAdmin);
    }

    @Test
    void missingMultipartInputsAreReportedAsBadRequests() throws Exception {
        mockMvc.perform(multipart(SKU_UPLOAD, ownerId).file(file()).with(role("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        mockMvc.perform(multipart(HttpMethod.PUT, CATEGORY_WRITE, ownerId).file(file()).with(role("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        mockMvc.perform(multipart(HttpMethod.PUT, BRAND_WRITE, ownerId).param("idempotencyKey", KEY)
                        .with(role("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        verifyNoInteractions(media, transactions, catalogAdmin);
    }

    @Test
    void adminUploadsCategoryImageAndReceivesPublicUrl() throws Exception {
        String url = storefrontUrl(MediaOwnerType.CATEGORY);
        when(transactions.categoryResponse(ownerId))
                .thenReturn(CategoryResponse.builder().id(ownerId).imageUrl(url).build());

        mockMvc.perform(multipart(HttpMethod.PUT, CATEGORY_WRITE, ownerId).file(file())
                        .param("idempotencyKey", KEY).with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.id").value(ownerId.toString()))
                .andExpect(jsonPath("$.data.imageUrl").value(url));
        verify(media).upload(eq(MediaOwnerType.CATEGORY), eq(ownerId), eq(KEY), any(InputStream.class), isNull());
    }

    @Test
    void adminUploadsBrandLogoAndReceivesPublicUrl() throws Exception {
        String url = storefrontUrl(MediaOwnerType.BRAND);
        when(transactions.brandResponse(ownerId))
                .thenReturn(BrandResponse.builder().id(ownerId).logoUrl(url).build());

        mockMvc.perform(multipart(HttpMethod.PUT, BRAND_WRITE, ownerId).file(file())
                        .param("idempotencyKey", KEY).with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.id").value(ownerId.toString()))
                .andExpect(jsonPath("$.data.logoUrl").value(url));
        verify(media).upload(eq(MediaOwnerType.BRAND), eq(ownerId), eq(KEY), any(InputStream.class), isNull());
    }

    @Test
    void uploadConflictUsesTheMediaErrorEnvelopeAndDoesNotReadTheResponseProjection() throws Exception {
        when(media.upload(eq(MediaOwnerType.BRAND), eq(ownerId), eq(KEY), any(InputStream.class), isNull()))
                .thenThrow(MediaException.conflict());

        mockMvc.perform(multipart(HttpMethod.PUT, BRAND_WRITE, ownerId).file(file())
                        .param("idempotencyKey", KEY).with(role("ADMIN")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("MEDIA_CONFLICT"));
        verifyNoInteractions(transactions);
    }

    @Test
    void oversizedImageReturns413WithoutReadingTheResponseProjection() throws Exception {
        when(media.upload(eq(MediaOwnerType.CATEGORY), eq(ownerId), eq(KEY), any(InputStream.class), isNull()))
                .thenThrow(MediaException.tooLarge());

        mockMvc.perform(multipart(HttpMethod.PUT, CATEGORY_WRITE, ownerId).file(file())
                        .param("idempotencyKey", KEY).with(role("ADMIN")))
                .andExpect(status().is(413))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("IMAGE_TOO_LARGE"));
        verifyNoInteractions(transactions);
    }

    @Test
    void adminDeletesSkuImageBySkuAndImageId() throws Exception {
        mockMvc.perform(delete(SKU_DELETE, ownerId, mediaId).with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.status").value(true));
        verify(catalogAdmin).deleteSkuImage(ownerId, mediaId);
    }

    @Test
    void adminDeletesCategoryImage() throws Exception {
        mockMvc.perform(delete(CATEGORY_WRITE, ownerId).with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.status").value(true));
        verify(media).clear(MediaOwnerType.CATEGORY, ownerId);
    }

    @Test
    void adminDeletesBrandLogo() throws Exception {
        mockMvc.perform(delete(BRAND_WRITE, ownerId).with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.status").value(true));
        verify(media).clear(MediaOwnerType.BRAND, ownerId);
    }

    @Test
    void allManagedWritesRejectAnonymousRequests() throws Exception {
        assertManagedWriteStatus(anonymous(), status().isUnauthorized());
    }

    @Test
    void allManagedWritesRejectCustomers() throws Exception {
        assertManagedWriteStatus(role("CUSTOMER"), status().isForbidden());
    }

    @Test
    void anonymousStorefrontRequestsStreamAndCloseAllImageTypesWithSafeHeaders() throws Exception {
        for (var type : MediaOwnerType.values()) {
            var stream = new TrackedStream();
            var opens = new AtomicInteger();
            when(media.download(type, ownerId, mediaId)).thenReturn(download(stream, opens));

            mockMvc.perform(get(storefrontUrl(type)))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.IMAGE_PNG))
                    .andExpect(header().string(HttpHeaders.CONTENT_LENGTH, String.valueOf(IMAGE_BYTES.length)))
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(content().bytes(IMAGE_BYTES));

            assertThat(opens.get()).as("%s stream opens", type).isEqualTo(1);
            assertThat(stream.closed).as("%s stream closed", type).isTrue();
        }
    }

    @Test
    void publicCacheSeparatesBrowserAndEdgeLifetimes() {
        when(media.download(MediaOwnerType.SKU, ownerId, mediaId))
                .thenReturn(download(new TrackedStream(), new AtomicInteger()));
        var controller = new CatalogMediaStorefrontController(media, MediaTestSettings.CDN);
        var response = controller.sku(ownerId, mediaId);

        assertThat(response.getHeaders().getCacheControl()).contains("public", "max-age=3600", "s-maxage=86400");
    }

    @Test
    void storefrontDoesNotOpenTheStreamUntilTheResponseBodyIsRead() throws Exception {
        var stream = new TrackedStream();
        var opens = new AtomicInteger();
        when(media.download(MediaOwnerType.SKU, ownerId, mediaId)).thenReturn(download(stream, opens));

        var response = new CatalogMediaStorefrontController(media, MediaTestSettings.DIRECT).sku(ownerId, mediaId);

        assertThat(opens.get()).isZero();
        var body = response.getBody();
        assertThat(body).isNotNull();
        try (var input = body.getInputStream()) {
            assertThat(input.readAllBytes()).containsExactly(IMAGE_BYTES);
        }
        assertThat(opens.get()).isEqualTo(1);
    }

    @Test
    void storefrontUsesTheSameNotFoundResponseForInvisibleImagesOfAllOwnerTypes() throws Exception {
        for (var type : MediaOwnerType.values()) {
            when(media.download(type, ownerId, mediaId)).thenThrow(MediaException.notFound());

            mockMvc.perform(get(storefrontUrl(type)))
                    .andExpect(status().isNotFound())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.status").value(false))
                    .andExpect(jsonPath("$.errorCode").value("MEDIA_NOT_FOUND"));
        }
    }

    private void assertManagedWriteStatus(RequestPostProcessor principal, ResultMatcher expected) throws Exception {
        mockMvc.perform(multipart(SKU_UPLOAD, ownerId).file(file()).file(metadata(SKU_METADATA)).with(principal))
                .andExpect(expected);
        mockMvc.perform(multipart(HttpMethod.PUT, CATEGORY_WRITE, ownerId).file(file())
                        .param("idempotencyKey", KEY).with(principal))
                .andExpect(expected);
        mockMvc.perform(multipart(HttpMethod.PUT, BRAND_WRITE, ownerId).file(file())
                        .param("idempotencyKey", KEY).with(principal))
                .andExpect(expected);
        mockMvc.perform(delete(SKU_DELETE, ownerId, mediaId).with(principal)).andExpect(expected);
        mockMvc.perform(delete(CATEGORY_WRITE, ownerId).with(principal)).andExpect(expected);
        mockMvc.perform(delete(BRAND_WRITE, ownerId).with(principal)).andExpect(expected);
        verifyNoInteractions(media, transactions, catalogAdmin);
    }

    private String storefrontUrl(MediaOwnerType type) {
        return MANAGED + switch (type) {
            case SKU -> "/skus/" + ownerId + "/images/" + mediaId;
            case CATEGORY -> "/categories/" + ownerId + "/" + mediaId;
            case BRAND -> "/brands/" + ownerId + "/" + mediaId;
        };
    }

    private static RequestPostProcessor role(String role) {
        return jwt()
                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of(role)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static MockMultipartFile file() {
        return new MockMultipartFile("file", "milk.png", MediaType.IMAGE_PNG_VALUE, IMAGE_BYTES);
    }

    private static MockMultipartFile metadata(String json) {
        return new MockMultipartFile("metadata", "metadata.json", MediaType.APPLICATION_JSON_VALUE,
                json.getBytes(StandardCharsets.UTF_8));
    }

    private static ImageDownload download(TrackedStream stream, AtomicInteger opens) {
        return new ImageDownload(MediaType.IMAGE_PNG_VALUE, IMAGE_BYTES.length, SHA256, () -> {
            opens.incrementAndGet();
            return stream;
        });
    }

    private static class TrackedStream extends ByteArrayInputStream {
        private boolean closed;

        private TrackedStream() {
            super(IMAGE_BYTES);
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
