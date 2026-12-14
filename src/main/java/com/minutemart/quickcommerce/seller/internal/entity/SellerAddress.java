package com.minutemart.quickcommerce.seller.internal.entity;

import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressDetails;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "seller_address", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SellerAddress {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "address_type", nullable = false, updatable = false, length = 16)
    private SellerAddressType addressType;

    @Column(name = "address_line_1", nullable = false, length = 255)
    private String addressLine1;

    @Column(name = "address_line_2", length = 255)
    private String addressLine2;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "state", nullable = false, length = 100)
    private String state;

    @Column(name = "postal_code", nullable = false, length = 6)
    private String postalCode;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @Column(name = "is_default", nullable = false)
    private boolean defaultAddress;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public SellerAddress(UUID sellerId, SellerAddressDetails details, boolean firstOfType, Instant now) {
        this.sellerId = Objects.requireNonNull(sellerId);
        addressType = Objects.requireNonNull(details.addressType());
        if (!firstOfType && !addressType.allowsMultiple()) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_ADDRESS_ALREADY_EXISTS);
        }
        defaultAddress = firstOfType;
        createdAt = Objects.requireNonNull(now);
        apply(details, now);
    }

    public void revise(SellerAddressDetails details, long expectedVersion, Instant now) {
        if (version != expectedVersion) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_ADDRESS_VERSION_CONFLICT);
        }
        if (addressType != details.addressType()) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_ADDRESS_TYPE_IMMUTABLE);
        }
        apply(details, now);
    }

    public void markDefault(Instant now) {
        defaultAddress = true;
        updatedAt = now;
    }

    public void clearDefault(Instant now) {
        if (!addressType.allowsMultiple()) {
            throw new IllegalStateException("A singleton address must remain the default.");
        }
        defaultAddress = false;
        updatedAt = now;
    }

    private void apply(SellerAddressDetails details, Instant now) {
        addressLine1 = Objects.requireNonNull(details.addressLine1());
        addressLine2 = details.addressLine2();
        city = Objects.requireNonNull(details.city());
        state = Objects.requireNonNull(details.state());
        postalCode = Objects.requireNonNull(details.postalCode());
        countryCode = Objects.requireNonNull(details.countryCode());
        updatedAt = Objects.requireNonNull(now);
    }
}
