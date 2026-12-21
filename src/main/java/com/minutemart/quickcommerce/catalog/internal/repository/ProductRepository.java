package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.internal.entity.Product;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :productId")
    Optional<Product> findByIdForUpdate(@Param("productId") UUID productId);

    Page<Product> findAllByStatus(ProductStatus status, Pageable pageable);

    Page<Product> findAllByStatusAndCategoryId(ProductStatus status, UUID categoryId, Pageable pageable);

    Page<Product> findAllByStatusAndBrandId(ProductStatus status, UUID brandId, Pageable pageable);

    Page<Product> findAllByStatusAndCategoryIdAndBrandId(
            ProductStatus status, UUID categoryId, UUID brandId, Pageable pageable);

    Optional<Product> findByIdAndStatus(UUID id, ProductStatus status);

    Optional<Product> findBySlugAndStatus(String slug, ProductStatus status);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);
}
