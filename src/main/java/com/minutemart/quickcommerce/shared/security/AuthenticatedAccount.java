package com.minutemart.quickcommerce.shared.security;

import com.minutemart.quickcommerce.shared.exception.BusinessException;
import com.minutemart.quickcommerce.shared.response.CommonErrorCode;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

public final class AuthenticatedAccount {

    private AuthenticatedAccount() {
    }

    public static UUID accountId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, CommonErrorCode.UNAUTHORIZED);
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, CommonErrorCode.UNAUTHORIZED);
        }
    }
}
