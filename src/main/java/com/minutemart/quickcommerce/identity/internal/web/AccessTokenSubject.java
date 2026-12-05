package com.minutemart.quickcommerce.identity.internal.web;

import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

final class AccessTokenSubject {

    private AccessTokenSubject() {
    }

    static UUID accountId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw IdentityException.invalidRefreshToken();
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw IdentityException.invalidRefreshToken();
        }
    }
}
