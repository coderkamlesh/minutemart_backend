package com.minutemart.quickcommerce.customer.internal.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.ProfileImageAttachment;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import com.minutemart.quickcommerce.customer.internal.repository.ProfileImageAttachmentRepository;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileImageLifecycle;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileImageService;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileImageTransactions;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileService;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
import com.minutemart.quickcommerce.shared.media.ImageSanitizer;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoredObjectContent;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.api.StoredObjectSnapshot;
import jakarta.persistence.EntityManager;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = {CustomerProfileImageController.class, CustomerProfileController.class})
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class,
        CustomerProfileImageService.class, CustomerProfileImageTransactions.class, CustomerProfileImageLifecycle.class,
        CustomerProfileService.class})
@ActiveProfiles("dev")
class CustomerProfileImageWebTests {

    private static final String PROFILE = "/api/v1/customer/profile";
    private static final String MEDIA = PROFILE + "/_managed-media/";
    private static final String PNG = "image/png";
    private static final String FINGERPRINT = "a".repeat(64);
    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerRepository customers;

    @MockitoBean
    private ProfileImageAttachmentRepository attachments;

    @MockitoBean
    private EntityManager entityManager;

    @MockitoBean
    private StorageApi storage;

    private final Map<UUID, Customer> profiles = new HashMap<>();
    private final Map<UUID, ProfileImageAttachment> images = new HashMap<>();

    @BeforeEach
    void configureVisibilityProjection() {
        when(customers.findStatusByAccountId(any())).thenAnswer(call ->
                Optional.ofNullable(profiles.get(call.getArgument(0))).map(Customer::getStatus));
        when(attachments.findVisibleObject(any(), any(), eq(ProfileImageState.PUBLISHED),
                eq(CustomerStatus.ACTIVE))).thenAnswer(call -> {
                    UUID accountId = call.getArgument(0);
                    UUID imageId = call.getArgument(1);
                    return Optional.ofNullable(profiles.get(accountId))
                            .filter(profile -> profile.getStatus() == CustomerStatus.ACTIVE)
                            .filter(profile -> imageId.equals(profile.getProfileImageAttachmentId()))
                            .flatMap(profile -> Optional.ofNullable(images.get(imageId)))
                            .filter(image -> accountId.equals(image.getAccountId()))
                            .filter(image -> image.getState() == ProfileImageState.PUBLISHED)
                            .map(ProfileImageAttachment::getStorageObjectId);
                });
    }

    @Test
    void multipartUploadPublishesReadableImageAndDeleteMakesItImmediatelyUnavailable() throws Exception {
        var owner = customer();
        UUID accountId = owner.getAccountId();
        var reference = new StoredObjectReference(UUID.randomUUID(), "customer", "PROFILE_IMAGE", accountId);
        var storedBytes = new AtomicReference<byte[]>();
        when(attachments.saveAndFlush(any(ProfileImageAttachment.class))).thenAnswer(call -> {
            ProfileImageAttachment image = call.getArgument(0);
            images.put(image.getId(), image);
            return image;
        });
        when(attachments.findById(any())).thenAnswer(call ->
                Optional.ofNullable(images.get(call.getArgument(0))));
        when(storage.store(any(), any(), any())).thenAnswer(call -> {
            Function<StoredObjectSnapshot, ProfileImageAttachment> stage = call.getArgument(2);
            var attachment = stage.apply(new StoredObjectSnapshot(
                    reference.objectId(), StorageObjectStatus.PENDING, PNG, null, null));
            InputStream bytes = call.getArgument(1);
            storedBytes.set(bytes.readAllBytes());
            return attachment;
        });
        when(storage.find(reference)).thenAnswer(call -> Optional.of(ready(reference, storedBytes.get())));
        when(storage.open(reference)).thenAnswer(call -> Optional.of(storedContent(storedBytes.get())));

        mockMvc.perform(multipart(HttpMethod.PUT, PROFILE + "/image")
                        .file(new MockMultipartFile("file", "avatar.png", PNG, png()))
                        .param("idempotencyKey", "web-profile")
                        .with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.data.accountId").value(accountId.toString()))
                .andExpect(jsonPath("$.data.profileImageUrl").value(containsString(MEDIA)));

        var image = images.get(owner.getProfileImageAttachmentId());
        assertThat(image).isNotNull();
        assertThat(image.getState()).isEqualTo(ProfileImageState.PUBLISHED);
        assertThat(owner.getProfileImageAttachmentId()).isEqualTo(image.getId());
        assertThat(image.getIdempotencyKey()).isEqualTo("web-profile");
        assertThat(image.getStorageObjectId()).isEqualTo(reference.objectId());
        var url = MEDIA + image.getId();

        mockMvc.perform(get(PROFILE).with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profileImageUrl").value(url));
        mockMvc.perform(get(url).with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(content().bytes(storedBytes.get()));
        mockMvc.perform(delete(PROFILE + "/image").with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
        mockMvc.perform(get(url).with(customerJwt(accountId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("MEDIA_NOT_FOUND"));
        assertThat(image.getState()).isEqualTo(ProfileImageState.DELETE_PENDING);
    }

    @Test
    void multipartUploadRequiresBothFileAndIdempotencyKey() throws Exception {
        UUID accountId = UUID.randomUUID();

        mockMvc.perform(multipart(HttpMethod.PUT, PROFILE + "/image")
                        .param("idempotencyKey", "web-profile").with(customerJwt(accountId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        mockMvc.perform(multipart(HttpMethod.PUT, PROFILE + "/image")
                        .file(new MockMultipartFile("file", "avatar.png", PNG, png()))
                        .with(customerJwt(accountId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        verifyNoInteractions(storage);
    }

    @Test
    void uploadRejectsInvalidOrOversizedImageWithoutReservingStorage() throws Exception {
        UUID accountId = customer().getAccountId();

        mockMvc.perform(multipart(HttpMethod.PUT, PROFILE + "/image")
                        .file(new MockMultipartFile("file", "avatar.png", PNG, new byte[] {1, 2, 3}))
                        .param("idempotencyKey", "invalid").with(customerJwt(accountId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_IMAGE"));
        mockMvc.perform(multipart(HttpMethod.PUT, PROFILE + "/image")
                        .file(new MockMultipartFile("file", "avatar.png", PNG,
                                new byte[ImageSanitizer.MAX_BYTES + 1]))
                        .param("idempotencyKey", "oversize").with(customerJwt(accountId)))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.errorCode").value("IMAGE_TOO_LARGE"));

        verifyNoInteractions(storage);
    }

    @Test
    void readUsesJwtSubjectAsAccountIdAndOnlyStreamsToOwner() throws Exception {
        var owner = customer();
        var anotherCustomer = customer();
        var image = publish(owner, "owner");
        String url = MEDIA + image.getId();

        mockMvc.perform(get(url))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(url).with(customerJwt(anotherCustomer.getAccountId(), owner.getAccountId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("MEDIA_NOT_FOUND"));
        verifyNoInteractions(storage);

        byte[] bytes = png();
        var reference = new StoredObjectReference(image.getStorageObjectId(), "customer", "PROFILE_IMAGE",
                owner.getAccountId());
        when(storage.find(reference)).thenReturn(Optional.of(ready(reference, bytes)));
        when(storage.open(reference)).thenReturn(Optional.of(storedContent(bytes)));

        mockMvc.perform(get(url).with(customerJwt(owner.getAccountId(), anotherCustomer.getAccountId())))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string(HttpHeaders.CONTENT_LENGTH, Integer.toString(bytes.length)))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(bytes));
    }

    @Test
    void inactiveOwnerCannotReadPublishedImage() throws Exception {
        var owner = customer();
        var image = publish(owner, "inactive");
        ReflectionTestUtils.setField(owner, "status", CustomerStatus.INACTIVE);

        mockMvc.perform(get(MEDIA + image.getId()).with(customerJwt(owner.getAccountId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_INACTIVE"));

        verifyNoInteractions(storage);
    }

    @Test
    void storageObjectIdAndStaleAttachmentIdReturn404WithoutTouchingStorage() throws Exception {
        var owner = customer();
        var stale = publish(owner, "stale");
        stale.retire(NOW);
        var current = publish(owner, "current");
        UUID accountId = owner.getAccountId();

        for (UUID id : List.of(stale.getId(), current.getStorageObjectId(), UUID.randomUUID())) {
            mockMvc.perform(get(MEDIA + id).with(customerJwt(accountId)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errorCode").value("MEDIA_NOT_FOUND"));
        }

        verifyNoInteractions(storage);
    }

    @Test
    void legacyUpdateCanEchoCurrentManagedUrlAndClearItDurably() throws Exception {
        var owner = customer();
        var image = publish(owner, "legacy");
        var staged = new ProfileImageAttachment(
                owner.getAccountId(), UUID.randomUUID(), "in-flight", FINGERPRINT, NOW);
        when(attachments.findByAccountIdAndState(owner.getAccountId(), ProfileImageState.STAGED))
                .thenReturn(List.of(staged));

        mockMvc.perform(legacyUpdate(owner.getAccountId(), MEDIA + image.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Priya"))
                .andExpect(jsonPath("$.data.profileImageUrl").value(MEDIA + image.getId()));
        assertThat(image.getState()).isEqualTo(ProfileImageState.PUBLISHED);
        assertThat(staged.getState()).isEqualTo(ProfileImageState.STAGED);

        mockMvc.perform(legacyUpdate(owner.getAccountId(), null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profileImageUrl").value(nullValue()));
        assertThat(owner.getProfileImageAttachmentId()).isNull();
        assertThat(image.getState()).isEqualTo(ProfileImageState.DELETE_PENDING);
        assertThat(staged.getState()).isEqualTo(ProfileImageState.DELETE_PENDING);
        verifyNoInteractions(storage);
    }

    @Test
    void legacyUpdateRejectsAnotherCustomersManagedUrlAndAnEncodedManagedUrl() throws Exception {
        var owner = customer();
        var image = publish(owner, "original");
        var otherImage = publish(customer(), "other");
        String anotherUrl = MEDIA + otherImage.getId();
        String encodedUrl = "https://images.example" + PROFILE + "/%255fmanaged-media/" + image.getId();

        for (String url : List.of(anotherUrl, encodedUrl)) {
            mockMvc.perform(legacyUpdate(owner.getAccountId(), url))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_MEDIA_URL"));
        }

        assertThat(owner.getFirstName()).isEqualTo("Aarav");
        assertThat(owner.getProfileImageAttachmentId()).isEqualTo(image.getId());
        assertThat(image.getState()).isEqualTo(ProfileImageState.PUBLISHED);
        assertThat(otherImage.getState()).isEqualTo(ProfileImageState.PUBLISHED);
        verifyNoInteractions(storage);
    }

    private Customer customer() {
        UUID accountId = UUID.randomUUID();
        var customer = new Customer(accountId, "Aarav", "Sharma", LocalDate.of(1998, 5, 14), NOW);
        ReflectionTestUtils.setField(customer, "id", UUID.randomUUID());
        profiles.put(accountId, customer);
        when(customers.findByAccountId(accountId)).thenReturn(Optional.of(customer));
        when(customers.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customers.saveAndFlush(customer)).thenReturn(customer);
        return customer;
    }

    private ProfileImageAttachment publish(Customer owner, String key) {
        var image = new ProfileImageAttachment(owner.getAccountId(), UUID.randomUUID(), key, FINGERPRINT, NOW);
        image.publish();
        owner.attachProfileImage(image.getId(), NOW);
        images.put(image.getId(), image);
        when(attachments.findById(image.getId())).thenReturn(Optional.of(image));
        return image;
    }

    private static MockHttpServletRequestBuilder legacyUpdate(UUID accountId, String url) {
        return put(PROFILE).with(customerJwt(accountId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstName":"Priya","dateOfBirth":"1998-05-14","profileImageUrl":%s}
                        """.formatted(url == null ? "null" : "\"" + url + "\""));
    }

    private static JwtRequestPostProcessor customerJwt(UUID accountId) {
        return customerJwt(accountId, accountId);
    }

    private static JwtRequestPostProcessor customerJwt(UUID subject, UUID accountIdClaim) {
        return jwt().jwt(b -> b.subject(subject.toString())
                        .claim("accountId", accountIdClaim.toString()).claim("roles", List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private static StoredObjectSnapshot ready(StoredObjectReference reference, byte[] bytes) {
        return new StoredObjectSnapshot(reference.objectId(), StorageObjectStatus.READY, PNG, (long) bytes.length,
                ImageSanitizer.sha256(bytes));
    }

    private static StoredObjectContent storedContent(byte[] bytes) {
        return new StoredObjectContent(new ByteArrayInputStream(bytes), PNG, bytes.length, ImageSanitizer.sha256(bytes));
    }

    private static byte[] png() throws IOException {
        var output = new ByteArrayOutputStream();
        assertThat(ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output)).isTrue();
        return output.toByteArray();
    }
}
