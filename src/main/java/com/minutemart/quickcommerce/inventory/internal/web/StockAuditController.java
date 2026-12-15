package com.minutemart.quickcommerce.inventory.internal.web;

import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.enums.AuditKind;
import com.minutemart.quickcommerce.inventory.internal.service.StockAuditService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/{scope:stores|warehouses}/{site}")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StockAuditController {
    private final StockAuditService service;

    @PutMapping("/stock-counts/{id}/items")
    ResponseEntity<?> record(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id, @RequestParam long version, @Valid @RequestBody StockAudit.Readings input) {
        var result = service.record(StockSite.of(scope, site), TransferWeb.actor(jwt), id, version, input);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PostMapping("/stock-counts")
    ResponseEntity<?> createCount(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @Valid @RequestBody StockAudit.Count input) {
        var result = service.count(StockSite.of(scope, site), TransferWeb.actor(jwt), input);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/stock-counts")
    ResponseEntity<?> listCount(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @RequestParam(defaultValue = "0") int page) {
        var result = service.list(StockSite.of(scope, site), TransferWeb.actor(jwt), AuditKind.COUNT, page);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/stock-counts/{id}")
    ResponseEntity<?> getCount(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id) {
        var result = service.detail(StockSite.of(scope, site), TransferWeb.actor(jwt), AuditKind.COUNT, id);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/stock-counts/{id}/history")
    ResponseEntity<?> historyCount(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id) {
        var result = service.history(StockSite.of(scope, site), TransferWeb.actor(jwt), AuditKind.COUNT, id);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PatchMapping("/stock-counts/{id}/{action:approve|reject|cancel|start|submit}")
    ResponseEntity<?> changeCount(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id, @RequestParam long version, @PathVariable String action,
            @Valid @RequestBody(required = false) StockAudit.Decision decision) {
        var result = service.transition(StockSite.of(scope, site), TransferWeb.actor(jwt), AuditKind.COUNT, id, version, action, decision);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PostMapping("/stock-adjustments")
    ResponseEntity<?> createAdjustment(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @Valid @RequestBody StockAudit.Adjustment input) {
        var result = service.adjust(StockSite.of(scope, site), TransferWeb.actor(jwt), input);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/stock-adjustments")
    ResponseEntity<?> listAdjustment(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @RequestParam(defaultValue = "0") int page) {
        var result = service.list(StockSite.of(scope, site), TransferWeb.actor(jwt), AuditKind.ADJUSTMENT, page);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/stock-adjustments/{id}")
    ResponseEntity<?> getAdjustment(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id) {
        var result = service.detail(StockSite.of(scope, site), TransferWeb.actor(jwt), AuditKind.ADJUSTMENT, id);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/stock-adjustments/{id}/history")
    ResponseEntity<?> historyAdjustment(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id) {
        var result = service.history(StockSite.of(scope, site), TransferWeb.actor(jwt), AuditKind.ADJUSTMENT, id);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PatchMapping("/stock-adjustments/{id}/{action:approve|reject|cancel}")
    ResponseEntity<?> changeAdjustment(@AuthenticationPrincipal Jwt jwt, @PathVariable String scope, @PathVariable UUID site,
            @PathVariable UUID id, @RequestParam long version, @PathVariable String action,
            @Valid @RequestBody(required = false) StockAudit.Decision decision) {
        var result = service.transition(StockSite.of(scope, site), TransferWeb.actor(jwt), AuditKind.ADJUSTMENT, id, version, action, decision);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }
}
