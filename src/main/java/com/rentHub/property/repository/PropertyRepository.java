package com.rentHub.property.repository;

import com.rentHub.property.entity.Property;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface PropertyRepository extends JpaRepository<Property, Long> {
    @Query(value = """
        SELECT DISTINCT p.* FROM properties p
        LEFT JOIN property_images pi ON pi.property_id = p.id
        WHERE p.active = true
          AND p.status = 'AVAILABLE'
          AND (:city IS NULL OR LOWER(p.city) LIKE LOWER(CONCAT('%', :city, '%')))
          AND (:type IS NULL OR p.type = :type)
          AND (:minPrice IS NULL OR p.price_per_month >= :minPrice)
          AND (:maxPrice IS NULL OR p.price_per_month <= :maxPrice)
          AND (:keyword IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.address) LIKE LOWER(CONCAT('%', :keyword, '%')))
        ORDER BY p.created_at DESC
        """,
            countQuery = """
        SELECT COUNT(DISTINCT p.id) FROM properties p
        WHERE p.active = true AND p.status = 'AVAILABLE'
          AND (:city IS NULL OR LOWER(p.city) LIKE LOWER(CONCAT('%', :city, '%')))
          AND (:type IS NULL OR p.type = :type)
          AND (:minPrice IS NULL OR p.price_per_month >= :minPrice)
          AND (:maxPrice IS NULL OR p.price_per_month <= :maxPrice)
          AND (:keyword IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.address) LIKE LOWER(CONCAT('%', :keyword, '%')))
        """,
            nativeQuery = true)
//    @Query(value = """
//            SELECT DISTINCT p.* FROM properties p
//                    LEFT JOIN property_images pi ON pi.property_id = p.id
//            WHERE p.active = true
//              AND p.status = 'AVAILABLE'
//              AND (:city IS NULL OR LOWER(p.city) LIKE LOWER(CONCAT('%', :city, '%')))
//              AND (:type IS NULL OR p.type = :type)
//              AND (:minPrice IS NULL OR p.price_per_month >= :minPrice)
//              AND (:maxPrice IS NULL OR p.price_per_month <= :maxPrice)
//              AND (:keyword IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
//                   OR LOWER(p.address) LIKE LOWER(CONCAT('%', :keyword, '%')))
//            ORDER BY p.created_at DESC
//    """, nativeQuery = true)
    Page<Property> searchProperties(
            @Param("city") String city,
            @Param("type") String type,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("keyword") String keyword,
            Pageable pageable
    );


    List<Property> findByLandlordIdAndActiveTrue(Long landlordId);

    Page<Property> findByActiveTrueAndStatus(Property.PropertyStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Property p WHERE p.id = :id")
    Optional<Property> findByIdWithLock(@Param("id") Long id);

}
