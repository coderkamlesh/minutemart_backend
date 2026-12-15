package com.minutemart.quickcommerce.inventory.internal.web;

import com.minutemart.quickcommerce.inventory.internal.dto.ResolveDiscrepancy;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferChange;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferDetails;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPage;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPosting;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferReceiptRequest;
import com.minutemart.quickcommerce.inventory.internal.dto.TransitPage;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import com.minutemart.quickcommerce.inventory.internal.service.TransferQuery;
import com.minutemart.quickcommerce.inventory.internal.service.TransferReceiptService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores/{storeId}/stock-transfers")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreTransferController {
    private final TransferQuery query;
    private final TransferReceiptService receipts;

    @GetMapping
    ResponseEntity<ApiResponse<TransferPage>> list(@PathVariable UUID storeId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) TransferStatus status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return TransferWeb.ok(query.list(StockLocationType.STORE, storeId, TransferWeb.actor(jwt), status, page, size),
                "Stock transfers retrieved.");
    }

    @GetMapping("/in-transit")
    ResponseEntity<ApiResponse<TransitPage>> transit(@PathVariable UUID storeId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return TransferWeb.ok(query.transit(StockLocationType.STORE, storeId, TransferWeb.actor(jwt), page, size),
                "Outstanding shipment lines retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<TransferDetails>> get(@PathVariable UUID storeId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return TransferWeb.ok(query.get(StockLocationType.STORE, storeId, id, TransferWeb.actor(jwt)),
                "Stock transfer retrieved.");
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<List<TransferChange>>> history(@PathVariable UUID storeId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return TransferWeb.ok(query.history(StockLocationType.STORE, storeId, id, TransferWeb.actor(jwt)),
                "Transfer history retrieved.");
    }

    @PostMapping("/{id}/dispatches/{dispatchId}/receipts")
    ResponseEntity<ApiResponse<TransferPosting>> receive(@PathVariable UUID storeId, @PathVariable UUID id,
            @PathVariable UUID dispatchId, @AuthenticationPrincipal Jwt jwt, @RequestParam long version,
            @Valid @RequestBody TransferReceiptRequest request) {
        return TransferWeb.posted(receipts.receive(storeId, id, dispatchId, TransferWeb.actor(jwt), version, request));
    }

    @PatchMapping("/{id}/discrepancies/{discrepancyId}/resolve")
    ResponseEntity<ApiResponse<TransferDetails>> resolve(@PathVariable UUID storeId, @PathVariable UUID id,
            @PathVariable UUID discrepancyId, @AuthenticationPrincipal Jwt jwt, @RequestParam long version,
            @Valid @RequestBody ResolveDiscrepancy request) {
        return TransferWeb.ok(receipts.resolve(storeId, id, discrepancyId, TransferWeb.actor(jwt), version, request),
                "Transfer discrepancy resolved.");
    }
}
