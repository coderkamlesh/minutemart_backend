package com.minutemart.quickcommerce.inventory.internal.web;

import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPosting;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import java.util.Set;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

final class TransferWeb {
    private TransferWeb() {}

    static TransferActor actor(Jwt jwt) {
        var id = AuthenticatedAccount.accountId(jwt);
        var roles = jwt.getClaimAsStringList("roles");
        return new TransferActor(id, roles == null ? Set.of() : Set.copyOf(roles));
    }

    static <T> ResponseEntity<ApiResponse<T>> ok(T value, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(value, message));
    }

    static ResponseEntity<ApiResponse<TransferPosting>> posted(TransferPosting result) {
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .cacheControl(CacheControl.noStore()).body(ApiResponse.success(result,
                        result.created() ? "Transfer posting recorded." : "Transfer posting retrieved."));
    }
}
