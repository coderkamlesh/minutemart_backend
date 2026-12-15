package com.minutemart.quickcommerce.warehouse.internal.web;

import static com.minutemart.quickcommerce.warehouse.internal.web.ReceivingWeb.actor;
import static com.minutemart.quickcommerce.warehouse.internal.web.ReceivingWeb.ok;

import com.minutemart.quickcommerce.warehouse.internal.dto.CancelSupplierReturnRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.CreateSupplierReturnRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.LinkReplacementRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.RecordCreditNoteRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReturnablePage;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnChange;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnSummary;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnStatus;
import com.minutemart.quickcommerce.warehouse.internal.service.SupplierReturnQuery;
import com.minutemart.quickcommerce.warehouse.internal.service.SupplierReturnService;
import com.minutemart.quickcommerce.warehouse.internal.service.SupplierReturnSettlement;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/v1/warehouses/{warehouseId}/supplier-returns")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SupplierReturnController {
    private final SupplierReturnService returns;
    private final SupplierReturnQuery query;
    private final SupplierReturnSettlement settlement;

    @GetMapping("/pending")
    ResponseEntity<ApiResponse<ReturnablePage>> pending(@PathVariable UUID warehouseId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(query.pending(warehouseId, actor(jwt), page, size), "Returnable batches retrieved.");
    }

    @PostMapping
    ResponseEntity<ApiResponse<SupplierReturnDetails>> create(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateSupplierReturnRequest request) {
        var result = returns.create(warehouseId, actor(jwt), request);
        if (!result.created()) {
            return ok(result.details(), "Supplier return retrieved.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result.details(), "Supplier return created."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<SupplierReturnPage>> list(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) SupplierReturnStatus status,
            @RequestParam(required = false) UUID goodsReceiptId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(query.list(warehouseId, actor(jwt), status, goodsReceiptId, page, size), "Supplier returns retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<SupplierReturnDetails>> details(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.details(warehouseId, id, actor(jwt)), "Supplier return retrieved.");
    }

    @PatchMapping("/{id}/dispatch")
    ResponseEntity<ApiResponse<SupplierReturnSummary>> dispatch(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal Jwt jwt) {
        return ok(returns.dispatch(warehouseId, id, version, actor(jwt)), "Supplier return dispatched.");
    }

    @PatchMapping("/{id}/cancel")
    ResponseEntity<ApiResponse<SupplierReturnSummary>> cancel(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CancelSupplierReturnRequest request) {
        return ok(returns.cancel(warehouseId, id, version, actor(jwt), request.reason()), "Supplier return cancelled.");
    }

    @PostMapping("/{id}/replacements")
    ResponseEntity<ApiResponse<SupplierReturnSummary>> replace(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody LinkReplacementRequest request) {
        return ok(settlement.replace(warehouseId, id, version, actor(jwt), request), "Replacement linked.");
    }

    @PostMapping("/{id}/credit-notes")
    ResponseEntity<ApiResponse<SupplierReturnSummary>> credit(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RecordCreditNoteRequest request) {
        return ok(settlement.credit(warehouseId, id, version, actor(jwt), request), "Credit note recorded.");
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<List<SupplierReturnChange>>> history(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.history(warehouseId, id, actor(jwt)), "Supplier return history retrieved.");
    }
}
