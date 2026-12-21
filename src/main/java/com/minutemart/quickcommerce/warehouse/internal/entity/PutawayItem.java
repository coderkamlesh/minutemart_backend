package com.minutemart.quickcommerce.warehouse.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "putaway_item", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PutawayItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "putaway_id", nullable = false, updatable = false)
    private UUID putawayId;

    @Column(name = "line_number", nullable = false, updatable = false)
    private int lineNumber;

    @Column(name = "goods_receipt_item_id", nullable = false, updatable = false)
    private UUID goodsReceiptItemId;

    @Column(name = "bin_id", nullable = false, updatable = false)
    private UUID binId;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "pack_volume_m3", nullable = false, updatable = false, precision = 27, scale = 15)
    private BigDecimal packVolumeM3;

    public PutawayItem(UUID putawayId, int lineNumber, UUID goodsReceiptItemId, UUID binId,
            int quantity, BigDecimal packVolumeM3) {
        this.putawayId = putawayId;
        this.lineNumber = lineNumber;
        this.goodsReceiptItemId = goodsReceiptItemId;
        this.binId = binId;
        this.quantity = quantity;
        this.packVolumeM3 = packVolumeM3;
    }
}
