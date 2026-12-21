package com.minutemart.quickcommerce.inventory.internal.web;

import com.minutemart.quickcommerce.inventory.internal.dto.DispatchRequest;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferChange;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferDetails;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPage;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPosting;
import com.minutemart.quickcommerce.inventory.internal.dto.TransitPage;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import com.minutemart.quickcommerce.inventory.internal.service.TransferCreationService;
import com.minutemart.quickcommerce.inventory.internal.service.TransferDispatchService;
import com.minutemart.quickcommerce.inventory.internal.service.TransferQuery;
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
@RequestMapping("/api/v1/warehouses/{warehouseId}/stock-transfers")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseTransferController {
    private final TransferQuery query;
    private final TransferCreationService creation;
    private final TransferDispatchService dispatch;

    @GetMapping
    ResponseEntity<ApiResponse<TransferPage>> list(@PathVariable UUID warehouseId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) TransferStatus status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return TransferWeb.ok(query.list(StockLocationType.WAREHOUSE, warehouseId, TransferWeb.actor(jwt), status, page, size),
                "Stock transfers retrieved.");
    }

    @GetMapping("/in-transit")
    ResponseEntity<ApiResponse<TransitPage>> transit(@PathVariable UUID warehouseId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return TransferWeb.ok(query.transit(StockLocationType.WAREHOUSE, warehouseId, TransferWeb.actor(jwt), page, size),
                "Outstanding shipment lines retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<TransferDetails>> get(@PathVariable UUID warehouseId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return TransferWeb.ok(query.get(StockLocationType.WAREHOUSE, warehouseId, id, TransferWeb.actor(jwt)),
                "Stock transfer retrieved.");
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<List<TransferChange>>> history(@PathVariable UUID warehouseId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return TransferWeb.ok(query.history(StockLocationType.WAREHOUSE, warehouseId, id, TransferWeb.actor(jwt)),
                "Transfer history retrieved.");
    }

    @PatchMapping("/{id}/allocate")
    ResponseEntity<ApiResponse<TransferDetails>> allocate(@PathVariable UUID warehouseId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version) {
        return TransferWeb.ok(creation.retry(warehouseId, id, version, TransferWeb.actor(jwt)),
                "Transfer allocation checked.");
    }

    @PostMapping("/{id}/dispatches")
    ResponseEntity<ApiResponse<TransferPosting>> dispatch(@PathVariable UUID warehouseId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version, @Valid @RequestBody DispatchRequest request) {
        return TransferWeb.posted(dispatch.dispatch(warehouseId, id, TransferWeb.actor(jwt), version, request));
    }
}
