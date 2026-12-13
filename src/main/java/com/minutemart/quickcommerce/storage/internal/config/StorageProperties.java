package com.minutemart.quickcommerce.storage.internal.config;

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
        String backend,
        // Uploads are buffered in memory up to this cap; keep the bound practical.
        @Min(1) @Max(52_428_800L) long maxUploadBytes,
        @NotNull Duration pendingTtl,
        @NotNull Duration writeLease,
        @NotNull Duration cleanupDelay,
        @NotNull Duration retiredAttemptRetention,
        @NotNull Path localRoot,
        @Valid Oci oci) {

    public record Oci(
            String region,
            String namespace,
            String bucket,
            String endpoint,
            @Valid Auth auth) {

        public record Auth(
                String mode,
                String configFilePath,
                String profile) {
        }
    }

    @AssertTrue(message = "Storage backend must be 'local' or 'oci'")
    public boolean isBackendValid() {
        return backend != null && (backend.equalsIgnoreCase("local") || backend.equalsIgnoreCase("oci"));
    }

    @AssertTrue(message = "Storage durations must be positive")
    public boolean isDurationsValid() {
        return isPositive(pendingTtl) && isPositive(writeLease) && isPositive(cleanupDelay)
                && isPositive(retiredAttemptRetention);
    }

    @AssertTrue(message = "OCI storage configuration is required when backend is 'oci'")
    public boolean isOciConfigValid() {
        if (backend == null || backend.equalsIgnoreCase("local")) {
            return true;
        }
        if (oci == null || isBlank(oci.region()) || isBlank(oci.namespace()) || isBlank(oci.bucket())
                || oci.auth() == null || isBlank(oci.auth().mode())) {
            return false;
        }
        String mode = oci.auth().mode();
        boolean modeValid = mode.equalsIgnoreCase("config-file")
                || mode.equalsIgnoreCase("instance-principal")
                || mode.equalsIgnoreCase("resource-principal");
        if (!modeValid) {
            return false;
        }
        if (mode.equalsIgnoreCase("config-file") && isBlank(oci.auth().profile())) {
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
