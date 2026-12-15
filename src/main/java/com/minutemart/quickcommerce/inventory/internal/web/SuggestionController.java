package com.minutemart.quickcommerce.inventory.internal.web;

import com.minutemart.quickcommerce.inventory.internal.dto.Suggestion;
import com.minutemart.quickcommerce.inventory.internal.service.SuggestionService;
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
@RequestMapping("/api/v1/stores/{store}/replenishment-suggestions")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SuggestionController {
    private final SuggestionService service;

    @GetMapping
    ResponseEntity<?> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @RequestParam(defaultValue = "0") int page) {
        var result = service.list(store, TransferWeb.actor(jwt), page);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @GetMapping("/{id}")
    ResponseEntity<?> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @PathVariable UUID id) {
        var result = service.get(store, TransferWeb.actor(jwt), id);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PostMapping("/refresh")
    ResponseEntity<?> refresh(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store) {
        var result = service.refresh(store, TransferWeb.actor(jwt));
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PatchMapping("/{id}/dismiss")
    ResponseEntity<?> dismiss(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @PathVariable UUID id, @RequestParam long version) {
        var result = service.dismiss(store, TransferWeb.actor(jwt), id, version);
        return TransferWeb.ok(result, "Inventory operation completed.");
    }

    @PostMapping("/convert")
    ResponseEntity<?> convert(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID store,
            @Valid @RequestBody Suggestion.Conversion input) {
        var result = service.converted(store, input, service.draft(store, TransferWeb.actor(jwt), input));
        return TransferWeb.ok(result, "Inventory operation completed.");
    }
}
