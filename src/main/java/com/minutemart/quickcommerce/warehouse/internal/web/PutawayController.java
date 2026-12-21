package com.minutemart.quickcommerce.warehouse.internal.web;

import static com.minutemart.quickcommerce.warehouse.internal.web.ReceivingWeb.actor;
import static com.minutemart.quickcommerce.warehouse.internal.web.ReceivingWeb.ok;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreatePutawayRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.EligibleBinPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayReceiptSummary;
import com.minutemart.quickcommerce.warehouse.internal.service.PutawayQuery;
import com.minutemart.quickcommerce.warehouse.internal.service.PutawayService;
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
class PutawayController {
    private final PutawayService putaways;
    private final PutawayQuery query;

    @GetMapping("/putaways/pending")
    ResponseEntity<ApiResponse<GoodsReceiptPage>> pending(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(query.pending(warehouseId, actor(jwt), page, size), "Pending putaways retrieved.");
    }

    @GetMapping("/goods-receipts/{id}/putaway-summary")
    ResponseEntity<ApiResponse<PutawayReceiptSummary>> summary(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.summary(warehouseId, id, actor(jwt)), "Putaway summary retrieved.");
    }

    @GetMapping("/putaways/eligible-bins")
    ResponseEntity<ApiResponse<EligibleBinPage>> eligible(@PathVariable UUID warehouseId,
            @RequestParam UUID goodsReceiptId, @RequestParam UUID goodsReceiptItemId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(query.eligible(warehouseId, goodsReceiptId, goodsReceiptItemId, actor(jwt), page, size),
                "Eligible bins retrieved.");
    }

    @PostMapping("/putaways")
    ResponseEntity<ApiResponse<PutawayDetails>> complete(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreatePutawayRequest request) {
        var result = putaways.complete(warehouseId, actor(jwt), request);
        if (!result.created()) {
            return ok(result.details(), "Putaway retrieved.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result.details(), "Putaway completed."));
    }

    @GetMapping("/putaways")
    ResponseEntity<ApiResponse<PutawayPage>> list(@PathVariable UUID warehouseId,
            @RequestParam(required = false) UUID goodsReceiptId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(query.list(warehouseId, goodsReceiptId, actor(jwt), page, size), "Putaways retrieved.");
    }

    @GetMapping("/putaways/{id}")
    ResponseEntity<ApiResponse<PutawayDetails>> details(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ok(query.details(warehouseId, id, actor(jwt)), "Putaway retrieved.");
    }
}
