package com.minutemart.quickcommerce.catalog.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.catalog.api.SkuCandidatePage;
import com.minutemart.quickcommerce.catalog.api.SkuCandidateQuery;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.repository.AttributeDefinitionRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.BrandRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.CatalogCandidateQueries;
import com.minutemart.quickcommerce.catalog.internal.repository.CategoryRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductComplianceRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductSkuRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuAttributeRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuBarcodeRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuImageRepository;
import com.minutemart.quickcommerce.shared.media.MediaTestSettings;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

class CatalogQueryServiceCandidateTest {

    private CatalogCandidateQueries candidates;
    private CatalogQueryService service;

    @BeforeEach
    void setUp() {
        candidates = mock(CatalogCandidateQueries.class);
        service = new CatalogQueryService(
                mock(CategoryRepository.class),
                mock(BrandRepository.class),
                mock(ProductRepository.class),
                mock(ProductSkuRepository.class),
                candidates,
                mock(SkuImageRepository.class),
                mock(SkuBarcodeRepository.class),
                mock(SkuAttributeRepository.class),
                mock(AttributeDefinitionRepository.class),
                mock(ProductComplianceRepository.class),
                new MediaUrlResolver(MediaTestSettings.DIRECT));
    }

    @Test
    void firstPageStartsAtSentinelAndEachItemResumesAfterItself() {
        UUID productId = UUID.randomUUID();
        SkuSnapshot first = sku(productId, "AMUL-1", "Amul 1L");
        SkuSnapshot second = sku(productId, "AMUL-2", "Amul 2L");
        SkuSnapshot third = sku(productId, "AMUL-3", "Amul 3L");

        when(candidates.findPublishedCandidates(eq("%"), eq(SkuStatus.ACTIVE),
                eq(ProductStatus.ACTIVE), eq(""), eq(new UUID(0, 0)), eq(PageRequest.of(0, 3))))
                .thenReturn(List.of(first, second, third));

        SkuCandidatePage page = service.findPublishedCandidates(new SkuCandidateQuery(null, null, 2));

        assertThat(page.hasMore()).isTrue();
        assertThat(page.items()).extracting(item -> item.sku().id())
                .containsExactly(first.id(), second.id());

        when(candidates.findPublishedCandidates(anyString(), any(), any(), anyString(), any(),
                any(Pageable.class))).thenReturn(List.of());

        service.findPublishedCandidates(new SkuCandidateQuery(null, page.items().getLast().cursor(), 2));

        ArgumentCaptor<String> names = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<UUID> ids = ArgumentCaptor.forClass(UUID.class);
        verify(candidates, times(2)).findPublishedCandidates(anyString(), any(), any(),
                names.capture(), ids.capture(), any(Pageable.class));
        assertThat(names.getAllValues()).containsExactly("", "Amul Taaza");
        assertThat(ids.getAllValues()).containsExactly(new UUID(0, 0), second.id());
    }

    @Test
    void keywordIsTrimmedLowercasedAndEscaped() {
        when(candidates.findPublishedCandidates(anyString(), any(), any(), anyString(), any(),
                any(Pageable.class))).thenReturn(List.of());

        service.findPublishedCandidates(new SkuCandidateQuery("  50% Off!  ", null, 5));

        verify(candidates).findPublishedCandidates(eq("%50!% off!!%"), eq(SkuStatus.ACTIVE),
                eq(ProductStatus.ACTIVE), eq(""), eq(new UUID(0, 0)), eq(PageRequest.of(0, 6)));
    }

    @Test
    void invalidLimitKeywordAndCursorAreRejected() {
        assertThatThrownBy(() -> service.findPublishedCandidates(new SkuCandidateQuery(null, null, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findPublishedCandidates(new SkuCandidateQuery(null, null, 101)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findPublishedCandidates(
                new SkuCandidateQuery("x".repeat(101), null, 5)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.findPublishedCandidates(
                new SkuCandidateQuery(null, "not-a-cursor", 5)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static SkuSnapshot sku(UUID productId, String skuCode, String name) {
        return SkuSnapshot.builder().id(UUID.randomUUID()).productId(productId).productName("Amul Taaza")
                .skuCode(skuCode).name(name).packQuantity(BigDecimal.ONE).unitOfMeasure(UnitOfMeasure.PIECE)
                .storageType(StorageType.AMBIENT).status(SkuStatus.ACTIVE).build();
    }
}
