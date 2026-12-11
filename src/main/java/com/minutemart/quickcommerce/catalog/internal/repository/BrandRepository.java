package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.internal.entity.Brand;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface BrandRepository extends JpaRepository<Brand, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Brand b where b.id = :id")
    Optional<Brand> findByIdForUpdate(@Param("id") UUID id);

    List<Brand> findAllByStatusOrderByNameAsc(CatalogStatus status);

    List<Brand> findAllByOrderByNameAsc();

    Optional<Brand> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);
}
