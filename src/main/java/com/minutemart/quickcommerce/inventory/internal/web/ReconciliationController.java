package com.minutemart.quickcommerce.inventory.internal.web;

import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.service.ReconciliationService;
import com.minutemart.quickcommerce.inventory.internal.service.StockSite;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/{scope:stores|warehouses}/{site}")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReconciliationController {
    private final ReconciliationService service;

    @PostMapping("/inventory-reconciliations")
    ResponseEntity<?> start(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site) {
        var result = service.start(StockSite.of(scope, site), TransferWeb.actor(jwt));
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/inventory-reconciliations")
    ResponseEntity<?> list(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @RequestParam(defaultValue = "0") int page) {
        var result = service.list(StockSite.of(scope, site), TransferWeb.actor(jwt), page);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/inventory-reconciliations/{id}")
    ResponseEntity<?> get(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id) {
        var result = service.get(StockSite.of(scope, site), TransferWeb.actor(jwt), id);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/inventory-reconciliations/{id}/issues")
    ResponseEntity<?> issues(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id) {
        var result = service.issues(StockSite.of(scope, site), TransferWeb.actor(jwt), id);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PostMapping("/inventory-reconciliation-issues/{id}/recheck")
    ResponseEntity<?> recheck(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id) {
        var result = service.check(StockSite.of(scope, site), TransferWeb.actor(jwt), id, null);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PatchMapping("/inventory-reconciliation-issues/{id}/resolve")
    ResponseEntity<?> resolve(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id, @Valid @RequestBody StockAudit.Decision input) {
        var result = service.check(StockSite.of(scope, site), TransferWeb.actor(jwt), id, input);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }
}
