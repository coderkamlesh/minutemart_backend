package com.minutemart.quickcommerce.storage.internal.adapter;

import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import com.oracle.bmc.auth.AbstractAuthenticationDetailsProvider;
import com.oracle.bmc.auth.ConfigFileAuthenticationDetailsProvider;
import com.oracle.bmc.auth.InstancePrincipalsAuthenticationDetailsProvider;
import com.oracle.bmc.auth.ResourcePrincipalAuthenticationDetailsProvider;
import com.oracle.bmc.objectstorage.ObjectStorageClient;
import java.io.IOException;
import org.springframework.stereotype.Component;

/**
 * Builds the OCI client from application-owned configuration. Provider credentials
 * and endpoints stay inside the storage module.
 */
@Component
public class OciObjectStorageClientFactory {

    public ObjectStorageClient create(StorageProperties.Oci oci) {
        var builder = ObjectStorageClient.builder();
        builder.endpoint(endpoint(oci));
        return builder.build(authenticationProvider(oci.auth()));
    }

    private AbstractAuthenticationDetailsProvider authenticationProvider(StorageProperties.Oci.Auth auth) {
        return switch (auth.mode()) {
            case INSTANCE_PRINCIPAL -> InstancePrincipalsAuthenticationDetailsProvider.builder().build();
            case RESOURCE_PRINCIPAL -> ResourcePrincipalAuthenticationDetailsProvider.builder().build();
            case CONFIG_FILE -> configFileProvider(auth);
        };
    }

    private ConfigFileAuthenticationDetailsProvider configFileProvider(StorageProperties.Oci.Auth auth) {
        try {
            if (auth.configFilePath() == null || auth.configFilePath().isBlank()) {
                return new ConfigFileAuthenticationDetailsProvider(auth.profile());
            }
            return new ConfigFileAuthenticationDetailsProvider(
                    auth.configFilePath(), auth.profile());
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load OCI config-file authentication.", ex);
        }
    }

    private String endpoint(StorageProperties.Oci oci) {
        if (oci.endpoint() != null && !oci.endpoint().isBlank()) {
            return oci.endpoint().trim();
        }
        return "https://objectstorage." + oci.region().trim() + ".oraclecloud.com";
    }
}
