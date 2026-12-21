package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.enums.BankAccountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record BankAccountDetails(
        @NotBlank @Size(max = 200) String beneficiaryName,
        @NotBlank @Pattern(regexp = "[0-9]{6,20}") String accountNumber,
        @NotNull BankAccountType accountType,
        @NotBlank @Pattern(regexp = "[A-Z]{4}0[A-Z0-9]{6}") String ifscCode) {

    public BankAccountDetails {
        beneficiaryName = beneficiaryName == null ? null : beneficiaryName.strip();
        accountNumber = accountNumber == null ? null : accountNumber.strip();
        ifscCode = ifscCode == null ? null : ifscCode.strip().toUpperCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return "BankAccountDetails[redacted]";
    }
}
