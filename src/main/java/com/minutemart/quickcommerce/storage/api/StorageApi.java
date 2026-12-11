package com.minutemart.quickcommerce.storage.api;

import java.io.InputStream;
import java.util.Optional;

public interface StorageApi {

    /**
     * Stores a new object, or returns the existing result for an idempotent replay
     * of the same owner, target and idempotency key. The caller retains ownership
     * of {@code content}; it is read only when a new upload is actually needed.
     */
    StoredObjectSnapshot store(StoreObjectCommand command, InputStream content);

    StoredObjectSnapshot reserve(StoreObjectCommand command);

    StoredObjectSnapshot uploadReserved(StoredObjectReference reference, InputStream content);

    Optional<StoredObjectSnapshot> find(StoredObjectReference reference);

    /** Claims an expired PENDING reservation atomically; a completed READY write wins. */
    boolean expirePending(StoredObjectReference reference);

    /**
     * Opens a READY object for reading. The returned stream must be closed by the caller.
     */
    Optional<StoredObjectContent> openReady(StoredObjectReference reference);

    /**
     * Marks the object for deletion and deletes it immediately when possible.
     *
     * @return true when the object is deleted; false when cleanup must retry later
     *         or the object does not exist
     */
    boolean requestDelete(StoredObjectReference reference);
}
