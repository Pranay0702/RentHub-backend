package com.rentHub.analytics.repository;

import com.rentHub.analytics.entity.PropertyView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public interface PropertyViewRepository extends JpaRepository<PropertyView, UUID> {

    long countByProperty_Id(UUID propertyId);

    @Query("SELECT COUNT(v) FROM PropertyView v WHERE v.property.landlord.id = :landlordId")
    long countByLandlordId(UUID landlordId);

    boolean existsByProperty_IdAndUser_IdAndViewedAtAfter(UUID propertyId, UUID userId, LocalDateTime after);

    java.util.List<PropertyView> findTop20ByUser_IdOrderByViewedAtDesc(UUID userId);
}
