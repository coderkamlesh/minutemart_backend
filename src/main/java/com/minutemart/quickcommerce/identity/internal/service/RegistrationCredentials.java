package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.PendingRegistrationInfo;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.RegistrationToken;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.RegistrationTokenRepository;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class RegistrationCredentials {
    private final RegistrationTokenRepository tokens;
    private final AccountRepository accounts;
    private final TokenCryptoService crypto;

    PendingRegistrationInfo validate(String rawToken) {
        RegistrationToken token = tokens.findByTokenHash(hash(rawToken))
                .orElseThrow(IdentityException::invalidRegistrationToken);
        checkToken(token, Instant.now());
        Account account = accounts.findById(token.getAccountId())
                .orElseThrow(IdentityException::invalidRegistrationToken);
        checkAccount(account);
        return new PendingRegistrationInfo(account.getId(), account.getPhoneNumber());
    }

    // Caller owns the identity transaction, including role assignment and session issuance.
    Account consume(String rawToken) {
        RegistrationToken token = tokens.findByTokenHashForUpdate(hash(rawToken))
                .orElseThrow(IdentityException::invalidRegistrationToken);
        Account account = accounts.findByIdForUpdate(token.getAccountId())
                .orElseThrow(IdentityException::invalidRegistrationToken);
        Instant now = Instant.now();
        checkToken(token, now);
        checkAccount(account);
        token.markConsumed(now);
        account.completeRegistration(now);
        account.recordLogin(now);
        return account;
    }

    private String hash(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw IdentityException.invalidRegistrationToken();
        }
        return crypto.hashOpaqueToken(rawToken);
    }

    private static void checkToken(RegistrationToken token, Instant now) {
        if (token.isConsumed() || token.isExpired(now)) {
            throw IdentityException.invalidRegistrationToken();
        }
    }

    private static void checkAccount(Account account) {
        if (account.isRegistrationCompleted()) {
            throw IdentityException.invalidRegistrationToken();
        }
        if (!account.isActive()) {
            throw IdentityException.accountUnavailable();
        }
    }
}
