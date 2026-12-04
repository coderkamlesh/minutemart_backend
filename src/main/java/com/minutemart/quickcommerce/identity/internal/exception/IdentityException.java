package com.minutemart.quickcommerce.identity.internal.exception;

import com.minutemart.quickcommerce.identity.internal.enums.IdentityErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public class IdentityException extends BusinessException {

    public IdentityException(HttpStatus status, IdentityErrorCode code) {
        super(status, code);
    }

    public static IdentityException invalidOtp() {
        return new IdentityException(
                HttpStatus.UNAUTHORIZED,
                IdentityErrorCode.INVALID_OTP);
    }

    public static IdentityException invalidRefreshToken() {
        return new IdentityException(
                HttpStatus.UNAUTHORIZED,
                IdentityErrorCode.INVALID_REFRESH_TOKEN);
    }

    public static IdentityException invalidRegistrationToken() {
        return new IdentityException(
                HttpStatus.UNAUTHORIZED,
                IdentityErrorCode.INVALID_REGISTRATION_TOKEN);
    }

    public static IdentityException accountUnavailable() {
        return new IdentityException(
                HttpStatus.FORBIDDEN,
                IdentityErrorCode.ACCOUNT_UNAVAILABLE);
    }

    public static IdentityException otpDeliveryFailed() {
        return new IdentityException(
                HttpStatus.SERVICE_UNAVAILABLE,
                IdentityErrorCode.OTP_DELIVERY_FAILED);
    }
}
