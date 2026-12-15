package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.Suggestion;
import com.minutemart.quickcommerce.store.api.StoreDemandApi;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SuggestionScan {
    private final StoreDemandApi stores;
    private final SuggestionService suggestions;

    @Scheduled(initialDelay = 900_000, fixedDelay = 900_000)
    public void scan() {
        UUID cursor = null;
        while (true) {
            var page = stores.storesAfter(cursor);
            for (var store : page) {
                try {
                    suggestions.refresh(store);
                } catch (RuntimeException ex) {
                    log.error("Suggestion refresh failed for store {}", store, ex);
                }
            }
            if (page.size() < 100) {
                return;
            }
            cursor = page.getLast();
        }
    }
}
