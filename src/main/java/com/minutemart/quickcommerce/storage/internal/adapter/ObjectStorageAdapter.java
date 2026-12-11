package com.minutemart.quickcommerce.storage.internal.adapter;

import java.io.InputStream;
import java.util.Optional;

/**
 * Internal port between the storage service and a concrete object store.
 * The bucket is passed per call so objects stay addressed by the bucket
 * recorded for them. Implementations must never expose provider types
 * beyond this package.
 */
public interface ObjectStorageAdapter {

    void put(String bucket, String objectKey, byte[] content, String contentType);

    InputStream get(String bucket, String objectKey);

    void delete(String bucket, String objectKey);

    Optional<RemoteObjectMetadata> head(String bucket, String objectKey);

    record RemoteObjectMetadata(String contentType, long sizeBytes) {
    }
}
