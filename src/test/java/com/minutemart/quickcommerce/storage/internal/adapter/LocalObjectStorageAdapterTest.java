package com.minutemart.quickcommerce.storage.internal.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import com.minutemart.quickcommerce.storage.internal.enums.StorageBackend;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalObjectStorageAdapterTest {

    private static final String KEY = "objects/restart";
    private static final String SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test
    void survivesRestartAndDeletesIdempotently(@TempDir Path root) throws IOException {
        var properties = properties(root);
        byte[] bytes = {'a', 'b', 'c'};
        new LocalObjectStorageAdapter(properties).put("local", KEY, bytes, "image/png", SHA256);

        var restarted = new LocalObjectStorageAdapter(properties);
        try (var stream = restarted.get("local", KEY)) {
            assertThat(stream.readAllBytes()).isEqualTo(bytes);
        }
        restarted.delete("local", KEY);
        restarted.delete("local", KEY);
        assertThat(Files.exists(root.resolve("local/" + KEY))).isFalse();
    }

    @Test
    void interruptedWriteStaysPrivateUntilCleanup(@TempDir Path root) throws IOException {
        var adapter = new LocalObjectStorageAdapter(properties(root));
        Path partial = root.resolve("local/" + KEY + ".part");
        Files.createDirectories(partial.getParent());
        Files.write(partial, new byte[] {1});

        assertThatThrownBy(() -> adapter.get("local", KEY)).isInstanceOf(StorageException.class);
        adapter.delete("local", KEY);
        assertThat(Files.exists(partial)).isFalse();
    }

    @Test
    void rejectsTraversalInBucketAndKey(@TempDir Path root) {
        var adapter = new LocalObjectStorageAdapter(properties(root));
        assertThatThrownBy(() -> adapter.delete("..", KEY)).isInstanceOf(StorageException.class);
        assertThatThrownBy(() -> adapter.delete("local", "objects/../../outside"))
                .isInstanceOf(StorageException.class);
    }

    private static StorageProperties properties(Path root) {
        Duration hour = Duration.ofHours(1);
        return new StorageProperties(StorageBackend.LOCAL, 1024, hour, hour, hour, hour, root, null);
    }
}
