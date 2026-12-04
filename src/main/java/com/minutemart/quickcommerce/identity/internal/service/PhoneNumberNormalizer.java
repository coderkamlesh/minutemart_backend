package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.enums.IdentityErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class PhoneNumberNormalizer {

    private static final Pattern INDIAN_10_DIGIT = Pattern.compile("^[6-9]\\d{9}$");
    private static final Pattern INDIAN_E164 = Pattern.compile("^\\+91[6-9]\\d{9}$");

    public String normalize(String rawPhoneNumber) {
        if (rawPhoneNumber == null || rawPhoneNumber.isBlank()) {
            throw invalidPhone();
        }
        String cleaned = rawPhoneNumber.replaceAll("[\\s\\-()]", "");
        if (INDIAN_E164.matcher(cleaned).matches()) {
            return cleaned;
        }
        if (cleaned.startsWith("91") && cleaned.length() == 12
                && INDIAN_10_DIGIT.matcher(cleaned.substring(2)).matches()) {
            return "+" + cleaned;
        }
        if (INDIAN_10_DIGIT.matcher(cleaned).matches()) {
            return "+91" + cleaned;
        }
        throw invalidPhone();
    }

    private static BusinessException invalidPhone() {
        return new BusinessException(
                HttpStatus.BAD_REQUEST,
                IdentityErrorCode.INVALID_PHONE_NUMBER);
    }
}
