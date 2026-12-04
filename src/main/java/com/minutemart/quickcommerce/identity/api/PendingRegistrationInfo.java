package com.minutemart.quickcommerce.identity.api;

import java.util.UUID;

public record PendingRegistrationInfo(UUID accountId, String phoneNumber) {
}
