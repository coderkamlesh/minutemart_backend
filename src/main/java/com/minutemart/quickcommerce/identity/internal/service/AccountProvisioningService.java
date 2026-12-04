package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class AccountProvisioningService {

    private final AccountRepository accountRepository;

    AccountProvisioningService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    UUID createIfAbsent(String normalizedPhoneNumber) {
        return accountRepository.findByPhoneNumber(normalizedPhoneNumber)
                .map(Account::getId)
                .orElseGet(() -> {
                    Account account = new Account(null, normalizedPhoneNumber, null);
                    return accountRepository.saveAndFlush(account).getId();
                });
    }

    UUID findOrCreateAccountId(String normalizedPhoneNumber) {
        return accountRepository.findByPhoneNumber(normalizedPhoneNumber)
                .map(Account::getId)
                .orElseGet(() -> {
                    try {
                        return createIfAbsent(normalizedPhoneNumber);
                    } catch (DataIntegrityViolationException ex) {
                        return accountRepository.findByPhoneNumber(normalizedPhoneNumber)
                                .map(Account::getId)
                                .orElseThrow(() -> ex);
                    }
                });
    }
}
