package com.minutemart.quickcommerce.identity.api;

import java.util.UUID;

public interface SellerRoleApi {
    void grantSellerRole(UUID ownerAccountId);
}
