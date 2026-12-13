package com.minutemart.quickcommerce.storage.internal.adapter;

import com.minutemart.quickcommerce.shared.media.ImageSanitizer;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class FakeObjectStorageAdapter implements ObjectStorageAdapter {

    private final Map<String, StoredObject> objects = new ConcurrentHashMap<>();

    @Override
    public void put(String bucket, String key, byte[] bytes, String contentType, String sha256) {
        put(bucket, key, bytes, contentType);
        if (!ImageSanitizer.sha256(objects.get(compositeKey(bucket, key)).content()).equals(sha256)) {
            throw StorageException.operationFailed(new IllegalStateException("Stored checksum mismatch"));
        }
    }

    public void put(String bucket, String objectKey, byte[] content, String contentType) {
        objects.put(compositeKey(bucket, objectKey),
                new StoredObject(Arrays.copyOf(content, content.length), contentType));
    }

    @Override
    public InputStream get(String bucket, String objectKey) {
        StoredObject stored = objects.get(compositeKey(bucket, objectKey));
        if (stored == null) {
            throw StorageException.objectNotFound();
        }
        return new ByteArrayInputStream(Arrays.copyOf(stored.content(), stored.content().length));
    }

    @Override
    public void delete(String bucket, String objectKey) {
        objects.remove(compositeKey(bucket, objectKey));
    }

    public Optional<RemoteObjectMetadata> head(String bucket, String objectKey) {
        StoredObject stored = objects.get(compositeKey(bucket, objectKey));
        if (stored == null) {
            return Optional.empty();
        }
        return Optional.of(new RemoteObjectMetadata(stored.contentType(), stored.content().length));
    }

    private static String compositeKey(String bucket, String objectKey) {
        return bucket + "\n" + objectKey;
    }

    public record RemoteObjectMetadata(String contentType, long sizeBytes) {}

    private record StoredObject(byte[] content, String contentType) {
    }
}
