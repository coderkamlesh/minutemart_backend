package com.minutemart.quickcommerce.storage.api;

import java.io.InputStream;
import java.util.Optional;
import java.util.function.Function;

public interface StorageApi {

    /**
     * Calls stage with the reservation (including replays) before reading any bytes.
     * The caller commits its attachment in that callback and may reject a conflicting replay.
     * Returns the callback result only when storage is READY. The caller owns the stream.
     */
    <T> T store(StoreObjectCommand command, InputStream content, Function<StoredObjectSnapshot, T> stage);

    Optional<StoredObjectSnapshot> find(StoredObjectReference reference);

    /** Opens a READY object. The caller must close the returned stream. */
    Optional<StoredObjectContent> open(StoredObjectReference reference);

    /** Returns false for an unknown reference or when cleanup needs to retry. */
    boolean delete(StoredObjectReference reference);
}
