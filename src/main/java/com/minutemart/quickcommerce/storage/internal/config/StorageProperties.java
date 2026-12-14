package com.minutemart.quickcommerce.storage.internal.config;

import com.minutemart.quickcommerce.storage.internal.enums.OciAuthMode;
import com.minutemart.quickcommerce.storage.internal.enums.StorageBackend;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("storage")
public record StorageProperties(
        @NotNull StorageBackend backend,
        // Uploads are buffered in memory up to this cap; keep the bound practical.
        @Min(1) @Max(52_428_800L) long maxUploadBytes,
        @NotNull Duration pendingTtl,
        @NotNull Duration writeLease,
        @NotNull Duration cleanupDelay,
        @NotNull Duration retiredAttemptRetention,
        Path localRoot,
        @Valid Oci oci) {

    public record Oci(
            String region,
            String namespace,
            String bucket,
            String endpoint,
            @Valid Auth auth) {

        public record Auth(
                OciAuthMode mode,
                String configFilePath,
                String profile) {
        }
    }

    @AssertTrue(message = "A local storage root is required when backend is 'local'")
    public boolean isLocalConfigValid() {
        return backend != StorageBackend.LOCAL || (localRoot != null && !localRoot.toString().isBlank());
    }

    @AssertTrue(message = "Storage durations must be positive")
    public boolean isDurationsValid() {
        return isPositive(pendingTtl) && isPositive(writeLease) && isPositive(cleanupDelay)
                && isPositive(retiredAttemptRetention);
    }

    @AssertTrue(message = "OCI storage configuration is required when backend is 'oci'")
    public boolean isOciConfigValid() {
        if (backend != StorageBackend.OCI) {
            return true;
        }
        if (oci == null || isBlank(oci.region()) || isBlank(oci.namespace()) || isBlank(oci.bucket())
                || oci.auth() == null || oci.auth().mode() == null) {
            return false;
        }
        if (oci.auth().mode() == OciAuthMode.CONFIG_FILE && isBlank(oci.auth().profile())) {
            return false;
        }
        return isBlank(oci.endpoint()) || oci.endpoint().startsWith("https://");
    }

    private static boolean isPositive(Duration duration) {
        return duration != null && !duration.isNegative() && !duration.isZero();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
