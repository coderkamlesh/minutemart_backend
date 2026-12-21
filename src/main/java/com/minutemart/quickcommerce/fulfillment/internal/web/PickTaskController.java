package com.minutemart.quickcommerce.fulfillment.internal.web;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PickOperation;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickSheet;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickTaskView;
import com.minutemart.quickcommerce.fulfillment.internal.dto.RemovalRequest;
import com.minutemart.quickcommerce.fulfillment.internal.dto.RemovalResponse;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ScanRequest;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ScanResult;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ShortageRequest;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.service.PickScanService;
import com.minutemart.quickcommerce.fulfillment.internal.service.PickTaskService;
import com.minutemart.quickcommerce.fulfillment.internal.service.RemovalService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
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
@RequestMapping("/api/v1/stores/{storeId}/pick-tasks")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PickTaskController {
    private final PickTaskService service;
    private final PickScanService scans;
    private final RemovalService removals;

    @GetMapping
    ResponseEntity<ApiResponse<List<PickTaskView>>> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @RequestParam(defaultValue = "0") int page) {
        var tasks = service.list(storeId, AuthenticatedAccount.accountId(jwt), roles(jwt), page);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(tasks, "Pick tasks fetched."));
    }

    @PostMapping("/{taskId}/claim")
    ResponseEntity<ApiResponse<PickTaskView>> claim(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID taskId) {
        var task = service.claim(storeId, taskId, AuthenticatedAccount.accountId(jwt), roles(jwt));
        return ResponseEntity.status(task.status() == PickStatus.CLAIMING ? 202 : 200)
                .cacheControl(CacheControl.noStore()).body(ApiResponse.success(task, "Pick claim status."));
    }

    @GetMapping("/{taskId}/allocations")
    ResponseEntity<ApiResponse<PickSheet>> allocations(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID taskId) {
        var sheet = scans.allocations(storeId, taskId, AuthenticatedAccount.accountId(jwt), roles(jwt));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(sheet, "Pick allocations fetched."));
    }

    @PostMapping("/{taskId}/scans")
    ResponseEntity<ApiResponse<ScanResult>> scan(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID taskId, @Valid @RequestBody ScanRequest request) {
        var receipt = scans.submit(storeId, taskId, AuthenticatedAccount.accountId(jwt), roles(jwt),
                PickOperation.scan(request));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(receipt, "Scan recorded."));
    }

    @PostMapping("/{taskId}/shortages")
    ResponseEntity<ApiResponse<ScanResult>> shortage(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID taskId, @Valid @RequestBody ShortageRequest request) {
        var receipt = scans.submit(storeId, taskId, AuthenticatedAccount.accountId(jwt), roles(jwt),
                PickOperation.shortage(request));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(receipt, "Shortage recorded. Review required."));
    }

    @PostMapping("/{taskId}/remove")
    ResponseEntity<ApiResponse<RemovalResponse>> remove(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID taskId, @Valid @RequestBody RemovalRequest request) {
        var result = removals.remove(storeId, taskId, AuthenticatedAccount.accountId(jwt), roles(jwt),
                request.operationId());
        return ResponseEntity.status(result.status() == PickStatus.POSTING ? 202 : 200)
                .cacheControl(CacheControl.noStore()).body(ApiResponse.success(result, "Stock removal status."));
    }

    private Set<String> roles(Jwt jwt) {
        var roles = jwt.getClaimAsStringList("roles");
        return roles == null ? Set.of() : Set.copyOf(roles);
    }
}
