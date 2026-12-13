package com.minutemart.quickcommerce.storage.internal.adapter;

import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("!prod")
@ConditionalOnProperty(prefix = "storage", name = "backend", havingValue = "local", matchIfMissing = true)
public class LocalObjectStorageAdapter implements ObjectStorageAdapter {

    private final Path root;

    public LocalObjectStorageAdapter(StorageProperties properties) {
        root = properties.localRoot().toAbsolutePath().normalize();
    }

    @Override
    public void put(String bucket, String objectKey, byte[] content, String contentType, String sha256) {
        Path target = resolve(bucket, objectKey);
        Path temporary = partial(target);
        try {
            Files.createDirectories(target.getParent());
            // Attempt-specific keys let cleanup remove partial files even after a crash.
            Files.write(temporary, content, StandardOpenOption.CREATE_NEW);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            throw StorageException.operationFailed(ex);
        }
    }

    @Override
    public InputStream get(String bucket, String objectKey) {
        try {
            return Files.newInputStream(resolve(bucket, objectKey), LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException ex) {
            throw StorageException.objectNotFound();
        } catch (IOException ex) {
            throw StorageException.operationFailed(ex);
        }
    }

    @Override
    public void delete(String bucket, String objectKey) {
        Path target = resolve(bucket, objectKey);
        try {
            Files.deleteIfExists(partial(target));
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw StorageException.operationFailed(ex);
        }
    }

    private Path resolve(String bucket, String objectKey) {
        if (!bucket.matches("[a-zA-Z0-9_-]+") || !objectKey.matches("objects/[a-zA-Z0-9_-]+")) {
            throw StorageException.invalidObjectState();
        }
        Path directory = root.resolve(bucket);
        Path target = directory.resolve(objectKey);
        if (Files.isSymbolicLink(directory) || Files.isSymbolicLink(target.getParent())) {
            throw StorageException.invalidObjectState();
        }
        return target;
    }

    private static Path partial(Path target) {
        return target.resolveSibling(target.getFileName() + ".part");
    }
}
