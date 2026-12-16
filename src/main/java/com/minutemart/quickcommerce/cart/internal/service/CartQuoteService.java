package com.minutemart.quickcommerce.cart.internal.service;

import com.minutemart.quickcommerce.cart.api.CartAddressSnapshot;
import com.minutemart.quickcommerce.cart.api.CartCheckout;
import com.minutemart.quickcommerce.cart.api.CartCheckoutLine;
import com.minutemart.quickcommerce.cart.api.CartInvalidReason;
import com.minutemart.quickcommerce.cart.internal.dto.CartLineResponse;
import com.minutemart.quickcommerce.cart.internal.dto.CartResponse;
import com.minutemart.quickcommerce.cart.internal.dto.CartServiceabilityResponse;
import com.minutemart.quickcommerce.cart.internal.entity.Cart;
import com.minutemart.quickcommerce.cart.internal.entity.CartItem;
import com.minutemart.quickcommerce.cart.internal.repository.CartItemRepository;
import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.customer.api.CustomerAddressApi;
import com.minutemart.quickcommerce.customer.api.CustomerAddressSnapshot;
import com.minutemart.quickcommerce.inventory.api.InventoryAvailabilityApi;
import com.minutemart.quickcommerce.inventory.api.StockAvailability;
import com.minutemart.quickcommerce.pricing.api.PriceQuote;
import com.minutemart.quickcommerce.pricing.api.PricingApi;
import com.minutemart.quickcommerce.promotion.api.OfferEvaluation;
import com.minutemart.quickcommerce.promotion.api.PromotionApi;
import com.minutemart.quickcommerce.promotion.api.PromotionLine;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityApi;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityDecision;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
import com.minutemart.quickcommerce.store.api.StoreAssortmentApi;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartQuoteService {
    private static final String SUPPORTED_CURRENCY = "INR";
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final CustomerAddressApi addresses;
    private final ServiceabilityApi serviceability;
    private final CatalogSkuApi catalog;
    private final StoreAssortmentApi assortment;
    private final InventoryAvailabilityApi availability;
    private final PricingApi pricing;
    private final PromotionApi promotions;
    private final CartItemRepository items;

    public CartResponse quote(Cart cart, UUID customerId, Instant quoteTime) {
        return evaluate(cart, customerId, quoteTime).response();
    }

    public CartCheckout checkout(Cart cart, UUID customerId, Instant quoteTime) {
        Evaluation evaluation = evaluate(cart, customerId, quoteTime);
        CartResponse response = evaluation.response();
        return CartCheckout.builder()
                .cartId(response.cartId())
                .revision(response.revision())
                .fingerprint(response.fingerprint())
                .addressId(response.addressId())
                .storeId(response.storeId())
                .address(evaluation.address())
                .currency(response.currency())
                .lines(response.lines().stream().map(CartQuoteService::checkoutLine).toList())
                .subtotal(response.subtotal())
                .discountTotal(response.discountTotal())
                .deliveryFee(response.deliveryFee())
                .handlingFee(response.handlingFee())
                .total(response.total())
                .quoteTime(response.quoteTime())
                .coverageRevision(response.serviceability() == null
                        ? null : response.serviceability().coverageRevision())
                .valid(response.valid())
                .invalidReasons(response.invalidReasons())
                .build();
    }

    private Evaluation evaluate(Cart cart, UUID customerId, Instant quoteTime) {
        if (cart == null) {
            return emptyEvaluation(quoteTime);
        }
        List<CartItem> cartItems = items.findAllByCartIdOrderByAddedAtAscSkuIdAsc(cart.getId());
        List<CartInvalidReason> cartReasons = new ArrayList<>();
        ServiceabilityDecision decision = serviceability.resolve(customerId, cart.getAddressId());
        if (decision == null || decision.outcome() != ServiceabilityOutcome.SERVICEABLE
                || decision.storeId() == null) {
            cartReasons.add(CartInvalidReason.ADDRESS_UNSERVICEABLE);
        } else if (!decision.storeId().equals(cart.getStoreId())) {
            cartReasons.add(CartInvalidReason.STORE_CHANGED);
        }
        if (cartItems.isEmpty()) {
            cartReasons.add(CartInvalidReason.EMPTY_CART);
        }

        CustomerAddressSnapshot address = addresses.findAddress(customerId, cart.getAddressId()).orElse(null);
        CartAddressSnapshot addressSnapshot = address == null ? null : toAddressSnapshot(address);

        UUID storeId = cart.getStoreId();
        Set<UUID> skuIds = cartItems.stream()
                .map(CartItem::getSkuId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<UUID, SkuSnapshot> skus = skuIds.isEmpty() ? Map.of() : orEmpty(catalog.findSkusByIds(skuIds));
        Set<UUID> eligible = skuIds.isEmpty() ? Set.of()
                : orEmpty(assortment.eligibleSkuIds(storeId, skuIds));
        Map<UUID, StockAvailability> stock = skuIds.isEmpty() ? Map.of()
                : orEmpty(availability.store(storeId, skuIds));
        Map<UUID, PriceQuote> prices = skuIds.isEmpty() ? Map.of()
                : orEmpty(pricing.findEffectivePrices(storeId, skuIds, quoteTime));

        List<PromotionLine> promotionLines = new ArrayList<>();
        for (CartItem item : cartItems) {
            PriceQuote quote = prices.get(item.getSkuId());
            if (quote != null && quote.amount() != null && SUPPORTED_CURRENCY.equals(quote.currency())) {
                promotionLines.add(new PromotionLine(
                        item.getSkuId(), quote.amount(), quote.currency(), item.getQuantity()));
            }
        }
        Map<UUID, OfferEvaluation> offers = promotionLines.isEmpty() ? Map.of()
                : orEmpty(promotions.evaluate(storeId, promotionLines, quoteTime));

        List<CartLineResponse> lines = new ArrayList<>();
        BigDecimal subtotal = ZERO;
        BigDecimal discountTotal = ZERO;
        for (CartItem item : cartItems) {
            UUID skuId = item.getSkuId();
            SkuSnapshot sku = skus.get(skuId);
            PriceQuote quote = prices.get(skuId);
            StockAvailability available = stock.get(skuId);
            OfferEvaluation offer = offers.get(skuId);

            List<CartInvalidReason> reasons = new ArrayList<>();
            if (sku == null || !eligible.contains(skuId)) {
                reasons.add(CartInvalidReason.SKU_UNAVAILABLE);
            }
            long availablePacks = available == null ? 0L : available.availableQuantity();
            if (available == null || availablePacks < item.getQuantity()) {
                reasons.add(CartInvalidReason.OUT_OF_STOCK);
            }
            boolean priceAvailable = quote != null && quote.amount() != null
                    && SUPPORTED_CURRENCY.equals(quote.currency());
            if (!priceAvailable) {
                reasons.add(CartInvalidReason.PRICE_UNAVAILABLE);
            }

            BigDecimal basePrice = priceAvailable ? quote.amount().setScale(2, RoundingMode.HALF_UP) : null;
            BigDecimal baseAmount = basePrice == null ? null
                    : basePrice.multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            BigDecimal discount = null;
            BigDecimal netAmount = null;
            if (baseAmount != null) {
                if (offer != null && offer.discount() != null && offer.net() != null) {
                    discount = offer.discount().setScale(2, RoundingMode.HALF_UP);
                    netAmount = offer.net().setScale(2, RoundingMode.HALF_UP);
                } else {
                    discount = ZERO;
                    netAmount = baseAmount;
                }
                subtotal = subtotal.add(baseAmount);
                discountTotal = discountTotal.add(discount);
            }

            lines.add(CartLineResponse.builder()
                    .skuId(skuId)
                    .skuName(sku == null ? null : sku.name())
                    .productName(sku == null ? null : sku.productName())
                    .packQuantity(sku == null ? null : sku.packQuantity())
                    .unitOfMeasure(sku == null || sku.unitOfMeasure() == null
                            ? null : sku.unitOfMeasure().name())
                    .imageUrl(sku == null ? null : sku.primaryImageUrl())
                    .quantity(item.getQuantity())
                    .availablePacks(availablePacks)
                    .valid(reasons.isEmpty())
                    .invalidReasons(reasons)
                    .basePrice(basePrice)
                    .baseAmount(baseAmount)
                    .discount(discount)
                    .netAmount(netAmount)
                    .currency(quote != null && quote.currency() != null ? quote.currency() : SUPPORTED_CURRENCY)
                    .priceId(quote == null ? null : quote.priceId())
                    .priceRevision(quote == null ? null : quote.revision())
                    .promotionId(offer == null ? null : offer.promotionId())
                    .promotionVersion(offer == null ? null : offer.promotionVersion())
                    .build());
        }

        BigDecimal deliveryFee = ZERO;
        BigDecimal handlingFee = ZERO;
        BigDecimal total = subtotal.subtract(discountTotal).add(deliveryFee).add(handlingFee)
                .setScale(2, RoundingMode.HALF_UP);
        boolean valid = cartReasons.isEmpty() && lines.stream().allMatch(CartLineResponse::valid);
        String fingerprint = fingerprint(cart, address, decision, lines, deliveryFee, handlingFee,
                SUPPORTED_CURRENCY);
        CartResponse response = CartResponse.builder()
                .cartId(cart.getId())
                .revision(cart.getVersion())
                .status(cart.getStatus())
                .addressId(cart.getAddressId())
                .storeId(cart.getStoreId())
                .serviceability(decision == null ? null : new CartServiceabilityResponse(
                        decision.outcome(), decision.storeId(), decision.coverageRevision()))
                .quoteTime(quoteTime)
                .currency(SUPPORTED_CURRENCY)
                .lines(lines)
                .subtotal(subtotal)
                .discountTotal(discountTotal)
                .deliveryFee(deliveryFee)
                .handlingFee(handlingFee)
                .total(total)
                .valid(valid)
                .invalidReasons(cartReasons)
                .fingerprint(fingerprint)
                .build();
        return new Evaluation(response, addressSnapshot);
    }

    private static Evaluation emptyEvaluation(Instant quoteTime) {
        List<CartInvalidReason> reasons = List.of(
                CartInvalidReason.ADDRESS_REQUIRED, CartInvalidReason.EMPTY_CART);
        CartResponse response = CartResponse.builder()
                .revision(0L)
                .quoteTime(quoteTime)
                .currency(SUPPORTED_CURRENCY)
                .lines(List.of())
                .subtotal(ZERO)
                .discountTotal(ZERO)
                .deliveryFee(ZERO)
                .handlingFee(ZERO)
                .total(ZERO)
                .valid(false)
                .invalidReasons(reasons)
                .fingerprint(emptyFingerprint(reasons))
                .build();
        return new Evaluation(response, null);
    }

    private static CartCheckoutLine checkoutLine(CartLineResponse line) {
        return CartCheckoutLine.builder()
                .skuId(line.skuId())
                .skuName(line.skuName())
                .productName(line.productName())
                .packQuantity(line.packQuantity())
                .unitOfMeasure(line.unitOfMeasure())
                .imageUrl(line.imageUrl())
                .quantity(line.quantity())
                .availablePacks(line.availablePacks())
                .valid(line.valid())
                .invalidReasons(line.invalidReasons())
                .basePrice(line.basePrice())
                .baseAmount(line.baseAmount())
                .discount(line.discount())
                .netAmount(line.netAmount())
                .currency(line.currency())
                .priceId(line.priceId())
                .priceRevision(line.priceRevision())
                .promotionId(line.promotionId())
                .promotionVersion(line.promotionVersion())
                .build();
    }

    private static CartAddressSnapshot toAddressSnapshot(CustomerAddressSnapshot address) {
        return CartAddressSnapshot.builder()
                .id(address.id())
                .recipientName(address.recipientName())
                .recipientPhone(address.recipientPhone())
                .addressLine1(address.addressLine1())
                .addressLine2(address.addressLine2())
                .landmark(address.landmark())
                .city(address.city())
                .state(address.state())
                .postalCode(address.postalCode())
                .countryCode(address.countryCode())
                .latitude(address.latitude())
                .longitude(address.longitude())
                .deliveryInstructions(address.deliveryInstructions())
                .build();
    }

    private static String fingerprint(Cart cart, CustomerAddressSnapshot address, ServiceabilityDecision decision,
            List<CartLineResponse> lines, BigDecimal deliveryFee, BigDecimal handlingFee, String currency) {
        StringBuilder canonical = new StringBuilder();
        field(canonical, "revision", Long.toString(cart.getVersion()));
        field(canonical, "addressId", uuid(cart.getAddressId()));
        field(canonical, "address", addressCanonical(address));
        field(canonical, "storeId", uuid(cart.getStoreId()));
        field(canonical, "serviceability", decision == null ? null
                : decision.outcome() + ":" + uuid(decision.storeId()) + ":" + decision.coverageRevision());
        field(canonical, "currency", currency);
        field(canonical, "deliveryFee", amount(deliveryFee));
        field(canonical, "handlingFee", amount(handlingFee));
        field(canonical, "lineCount", Integer.toString(lines.size()));
        for (CartLineResponse line : lines) {
            field(canonical, "skuId", uuid(line.skuId()));
            field(canonical, "quantity", Integer.toString(line.quantity()));
            field(canonical, "priceId", uuid(line.priceId()));
            field(canonical, "priceRevision", line.priceRevision() == null ? null : line.priceRevision().toString());
            field(canonical, "baseAmount", amount(line.baseAmount()));
            field(canonical, "discount", amount(line.discount()));
            field(canonical, "netAmount", amount(line.netAmount()));
            field(canonical, "promotionId", uuid(line.promotionId()));
            field(canonical, "promotionVersion", line.promotionVersion() == null
                    ? null : line.promotionVersion().toString());
            field(canonical, "lineCurrency", line.currency());
        }
        return sha256(canonical.toString());
    }

    private static String emptyFingerprint(List<CartInvalidReason> reasons) {
        StringBuilder canonical = new StringBuilder();
        field(canonical, "revision", "0");
        field(canonical, "currency", SUPPORTED_CURRENCY);
        field(canonical, "lineCount", "0");
        for (CartInvalidReason reason : reasons) {
            field(canonical, "reason", reason.name());
        }
        return sha256(canonical.toString());
    }

    private static String addressCanonical(CustomerAddressSnapshot address) {
        if (address == null) {
            return null;
        }
        StringBuilder canonical = new StringBuilder();
        field(canonical, "id", uuid(address.id()));
        field(canonical, "label", address.label() == null ? null : address.label().name());
        field(canonical, "customLabel", address.customLabel());
        field(canonical, "recipientName", address.recipientName());
        field(canonical, "recipientPhone", address.recipientPhone());
        field(canonical, "addressLine1", address.addressLine1());
        field(canonical, "addressLine2", address.addressLine2());
        field(canonical, "landmark", address.landmark());
        field(canonical, "city", address.city());
        field(canonical, "state", address.state());
        field(canonical, "postalCode", address.postalCode());
        field(canonical, "countryCode", address.countryCode());
        field(canonical, "latitude", address.latitude() == null ? null : address.latitude().toPlainString());
        field(canonical, "longitude", address.longitude() == null ? null : address.longitude().toPlainString());
        field(canonical, "deliveryInstructions", address.deliveryInstructions());
        field(canonical, "default", Boolean.toString(address.isDefault()));
        return canonical.toString();
    }

    private static void field(StringBuilder canonical, String name, String value) {
        canonical.append(name).append('=');
        if (value == null) {
            canonical.append("-1:");
        } else {
            canonical.append(value.length()).append(':').append(value);
        }
        canonical.append('|');
    }

    private static String uuid(UUID value) {
        return value == null ? null : value.toString();
    }

    private static String amount(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable.", ex);
        }
    }

    private static <T> Map<UUID, T> orEmpty(Map<UUID, T> map) {
        return map == null ? Map.of() : map;
    }

    private static <T> Set<T> orEmpty(Set<T> set) {
        return set == null ? Set.of() : set;
    }

    private record Evaluation(CartResponse response, CartAddressSnapshot address) {
    }
}
