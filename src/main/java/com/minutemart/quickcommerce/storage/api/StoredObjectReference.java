package com.minutemart.quickcommerce.storage.api;

import java.util.Objects;
import java.util.UUID;

/** Scope is supplied by the owning module, never by an HTTP client. */
public record StoredObjectReference(UUID objectId, String ownerModule, String ownerType, UUID ownerId) {
    public StoredObjectReference {
        Objects.requireNonNull(objectId);
        Objects.requireNonNull(ownerModule);
        Objects.requireNonNull(ownerType);
        Objects.requireNonNull(ownerId);
    }
}
