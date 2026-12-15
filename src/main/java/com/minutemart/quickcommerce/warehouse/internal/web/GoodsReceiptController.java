package com.minutemart.quickcommerce.warehouse.internal.web;

import static com.minutemart.quickcommerce.warehouse.internal.web.ReceivingWeb.actor;
import static com.minutemart.quickcommerce.warehouse.internal.web.ReceivingWeb.ok;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateGoodsReceiptRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingOrderPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingSummary;
import com.minutemart.quickcommerce.warehouse.internal.enums.GoodsReceiptStatus;
import com.minutemart.quickcommerce.warehouse.internal.service.GoodsReceiptQuery;
import com.minutemart.quickcommerce.warehouse.internal.service.GoodsReceiptService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/warehouses/{warehouseId}")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class GoodsReceiptController {
    private final GoodsReceiptService receiving;
    private final GoodsReceiptQuery query;

    @GetMapping("/purchase-orders/pending-receipt")
    ResponseEntity<ApiResponse<ReceivingOrderPage>> pending(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(query.pending(warehouseId, actor(jwt), page, size), "Pending deliveries retrieved.");
    }

    @GetMapping("/purchase-orders/{id}/receiving-summary")
    ResponseEntity<ApiResponse<ReceivingSummary>> summary(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.summary(warehouseId, id, actor(jwt)), "Receiving summary retrieved.");
    }

    @PostMapping("/goods-receipts")
    ResponseEntity<ApiResponse<GoodsReceiptDetails>> receive(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateGoodsReceiptRequest request) {
        var result = receiving.receive(warehouseId, actor(jwt), request);
        if (!result.created()) {
            return ok(result.details(), "Goods receipt retrieved.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result.details(), "Goods received for inspection."));
    }

    @GetMapping("/goods-receipts")
    ResponseEntity<ApiResponse<GoodsReceiptPage>> list(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) GoodsReceiptStatus status,
            @RequestParam(required = false) UUID purchaseOrderId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(query.list(warehouseId, actor(jwt), status, purchaseOrderId, page, size), "Goods receipts retrieved.");
    }

    @GetMapping("/goods-receipts/{id}")
    ResponseEntity<ApiResponse<GoodsReceiptDetails>> details(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.details(warehouseId, id, actor(jwt)), "Goods receipt retrieved.");
    }

    @GetMapping("/purchase-orders/{id}/goods-receipts")
    ResponseEntity<ApiResponse<GoodsReceiptPage>> history(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(query.list(warehouseId, actor(jwt), null, id, page, size), "Order receipts retrieved.");
    }
}
