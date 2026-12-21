package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.entity.SellerBankAccount;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerBankAccountRepository extends JpaRepository<SellerBankAccount, UUID> {
    Optional<SellerBankAccount> findBySellerId(UUID sellerId);

    List<SellerBankAccount> findBySellerIdIn(Set<UUID> ids);
}
