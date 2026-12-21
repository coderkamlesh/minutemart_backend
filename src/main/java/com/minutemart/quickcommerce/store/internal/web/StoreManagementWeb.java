package com.minutemart.quickcommerce.store.internal.web;

import com.minutemart.quickcommerce.store.internal.dto.StoreActor;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import java.util.Set;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

final class StoreManagementWeb {
    private StoreManagementWeb() {}

    static StoreActor actor(Jwt jwt) {
        var accountId = AuthenticatedAccount.accountId(jwt);
        var roles = jwt.getClaimAsStringList("roles");
        return new StoreActor(accountId, roles == null ? Set.of() : Set.copyOf(roles));
    }

    static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
