package com.minutemart.quickcommerce.order.internal.entity;

import com.minutemart.quickcommerce.cart.api.CartCheckoutLine;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.Line;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "order_item", schema = "\"order\"")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "order_id", updatable = false)
    private UUID orderId;
    @Column(name = "sku_id", updatable = false)
    private UUID skuId;
    @Column(name = "sku_name", updatable = false)
    private String skuName;
    @Column(name = "product_name", updatable = false)
    private String productName;
    @Column(name = "pack_quantity", updatable = false)
    private BigDecimal packQuantity;
    @Column(name = "unit_of_measure", updatable = false)
    private String unitOfMeasure;
    @Column(name = "image_url", updatable = false)
    private String imageUrl;
    @Column(name = "quantity", updatable = false)
    private int quantity;
    @Column(name = "base_price", updatable = false)
    private BigDecimal basePrice;
    @Column(name = "base_amount", updatable = false)
    private BigDecimal baseAmount;
    @Column(name = "discount", updatable = false)
    private BigDecimal discount;
    @Column(name = "net_amount", updatable = false)
    private BigDecimal netAmount;
    @Column(name = "price_id", updatable = false)
    private UUID priceId;
    @Column(name = "price_revision", updatable = false)
    private Long priceRevision;
    @Column(name = "promotion_id", updatable = false)
    private UUID promotionId;
    @Column(name = "promotion_version", updatable = false)
    private Long promotionVersion;

    public OrderItem(UUID orderId, CartCheckoutLine line) {
        this.orderId = orderId;
        skuId = line.skuId();
        skuName = line.skuName();
        productName = line.productName();
        packQuantity = line.packQuantity();
        unitOfMeasure = line.unitOfMeasure();
        imageUrl = line.imageUrl();
        quantity = line.quantity();
        basePrice = line.basePrice();
        baseAmount = line.baseAmount();
        discount = line.discount();
        netAmount = line.netAmount();
        priceId = line.priceId();
        priceRevision = line.priceRevision();
        promotionId = line.promotionId();
        promotionVersion = line.promotionVersion();
    }

    public Line packs() {
        return new Line(skuId, quantity);
    }
}
