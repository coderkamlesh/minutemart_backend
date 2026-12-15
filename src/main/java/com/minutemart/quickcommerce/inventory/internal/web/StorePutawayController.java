package com.minutemart.quickcommerce.inventory.internal.web;

import com.minutemart.quickcommerce.inventory.internal.dto.PutawayRequest;
import com.minutemart.quickcommerce.inventory.internal.service.StorePutawayService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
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
@RequestMapping("/api/v1/stores/{store}/stock-transfers")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StorePutawayController {
    private final StorePutawayService service;

    @GetMapping("/pending-putaway")
    ResponseEntity<?> pending(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @RequestParam(defaultValue = "0") int page) {
        var result = service.pending(store, TransferWeb.actor(jwt), page);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/{transfer}/receipts/{receipt}/putaway")
    ResponseEntity<?> progress(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @PathVariable UUID transfer, @PathVariable UUID receipt) {
        var result = service.progress(store, transfer, receipt, TransferWeb.actor(jwt));
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/{transfer}/receipts/{receipt}/items/{item}/compatible-bins")
    ResponseEntity<?> compatible(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @PathVariable UUID transfer, @PathVariable UUID receipt, @PathVariable UUID item) {
        var result = service.compatible(store, transfer, receipt, item, TransferWeb.actor(jwt));
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/{transfer}/putaways/{id}")
    ResponseEntity<?> placements(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @PathVariable UUID transfer, @PathVariable UUID id) {
        var result = service.placements(store, transfer, id, TransferWeb.actor(jwt));
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PostMapping("/{transfer}/receipts/{receipt}/putaways")
    ResponseEntity<?> post(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @PathVariable UUID transfer, @PathVariable UUID receipt,
            @RequestParam long version, @Valid @RequestBody PutawayRequest input) {
        var result = service.post(store, transfer, receipt, TransferWeb.actor(jwt), version, input);
        return TransferWeb.posted(result);
    }
}
