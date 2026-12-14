package com.minutemart.quickcommerce.catalog.internal.web;

import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogMediaService;
import com.minutemart.quickcommerce.shared.config.MediaProperties;
import com.minutemart.quickcommerce.shared.media.MediaResponses;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalog/_managed-media")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CatalogMediaStorefrontController {
    private final CatalogMediaService media;
    private final MediaProperties properties;

    @GetMapping("/skus/{skuId}/images/{imageId}")
    ResponseEntity<Resource> sku(@PathVariable UUID skuId, @PathVariable UUID imageId) {
        return MediaResponses.publicImage(media.download(MediaOwnerType.SKU, skuId, imageId), properties.cache());
    }

    @GetMapping("/categories/{categoryId}/{mediaId}")
    ResponseEntity<Resource> category(@PathVariable UUID categoryId, @PathVariable UUID mediaId) {
        return MediaResponses.publicImage(media.download(MediaOwnerType.CATEGORY, categoryId, mediaId), properties.cache());
    }

    @GetMapping("/brands/{brandId}/{mediaId}")
    ResponseEntity<Resource> brand(@PathVariable UUID brandId, @PathVariable UUID mediaId) {
        return MediaResponses.publicImage(media.download(MediaOwnerType.BRAND, brandId, mediaId), properties.cache());
    }
}
