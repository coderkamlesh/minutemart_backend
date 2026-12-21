package com.minutemart.quickcommerce.storage.internal.adapter;

import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import com.oracle.bmc.model.BmcException;
import com.oracle.bmc.objectstorage.ObjectStorageClient;
import com.oracle.bmc.objectstorage.requests.DeleteObjectRequest;
import com.oracle.bmc.objectstorage.requests.GetObjectRequest;
import com.oracle.bmc.objectstorage.model.ChecksumAlgorithm;
import com.oracle.bmc.objectstorage.requests.PutObjectRequest;
import jakarta.annotation.PreDestroy;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(prefix = "storage", name = "backend", havingValue = "oci")
public class OciObjectStorageAdapter implements ObjectStorageAdapter {

    private final ObjectStorageClient client;
    private final String namespace;

    public OciObjectStorageAdapter(
            StorageProperties properties, OciObjectStorageClientFactory clientFactory) {
        StorageProperties.Oci oci = properties.oci();
        this.client = clientFactory.create(oci);
        this.namespace = oci.namespace();
    }

    @PreDestroy
    void close() {
        client.close();
    }

    @Override
    public void put(String bucket, String objectKey, byte[] content, String contentType, String sha256) {
        try {
            client.putObject(PutObjectRequest.builder()
                    .namespaceName(namespace)
                    .bucketName(bucket)
                    .objectName(objectKey)
                    .contentType(contentType)
                    .contentLength((long) content.length)
                    .opcChecksumAlgorithm(ChecksumAlgorithm.Sha256)
                    .opcContentSha256(Base64.getEncoder().encodeToString(HexFormat.of().parseHex(sha256)))
                    .putObjectBody(new ByteArrayInputStream(content))
                    .build());
        } catch (BmcException ex) {
            throw StorageException.operationFailed(ex);
        }
    }

    @Override
    public InputStream get(String bucket, String objectKey) {
        try {
            return client.getObject(GetObjectRequest.builder()
                    .namespaceName(namespace)
                    .bucketName(bucket)
                    .objectName(objectKey)
                    .build()).getInputStream();
        } catch (BmcException ex) {
            if (ex.getStatusCode() == 404) {
                throw StorageException.objectNotFound();
            }
            throw StorageException.operationFailed(ex);
        }
    }

    @Override
    public void delete(String bucket, String objectKey) {
        try {
            client.deleteObject(DeleteObjectRequest.builder()
                    .namespaceName(namespace)
                    .bucketName(bucket)
                    .objectName(objectKey)
                    .build());
        } catch (BmcException ex) {
            if (ex.getStatusCode() != 404) {
                throw StorageException.operationFailed(ex);
            }
        }
    }
}
