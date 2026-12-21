package com.minutemart.quickcommerce.search.internal.web;

import com.minutemart.quickcommerce.search.internal.dto.SearchResponse;
import com.minutemart.quickcommerce.search.internal.service.SearchService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customer/search")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SearchController {

    private final SearchService searchService;

    @GetMapping
    ResponseEntity<ApiResponse<SearchResponse>> search(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam UUID addressId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit) {
        SearchResponse response = searchService.search(
                AuthenticatedAccount.accountId(jwt), addressId, q, cursor, limit);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(response, "Search results fetched successfully."));
    }
}
