package com.minutemart.quickcommerce.storage.internal.adapter;

import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * In-memory adapter for local development and tests. Never active in the prod
 * profile. Content does not survive a restart.
 */
@Service
@Profile("!prod")
@ConditionalOnProperty(prefix = "storage", name = "backend", havingValue = "fake", matchIfMissing = true)
public class FakeObjectStorageAdapter implements ObjectStorageAdapter {

    private final Map<String, StoredObject> objects = new ConcurrentHashMap<>();

    @Override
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

    @Override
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

    private record StoredObject(byte[] content, String contentType) {
    }
}
