package com.rentHub.property.repository;

import com.rentHub.property.entity.Property;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PropertyRepository extends JpaRepository<Property, UUID>, JpaSpecificationExecutor<Property> {

    /** SELECT ... FOR UPDATE: every booking change on a property waits here, so it cannot be let twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Property p WHERE p.id = :id")
    Optional<Property> findByIdWithLock(@Param("id") UUID id);

    List<Property> findByLandlord_IdAndDeletedFalseOrderByCreatedAtDesc(UUID landlordId);

    Page<Property> findByDeletedFalse(Pageable pageable);

    long countByDeletedFalse();

    long countByLandlord_IdAndDeletedFalse(UUID landlordId);

    long countByLandlord_IdAndDeletedFalseAndActiveTrueAndAvailabilityStatus(
            UUID landlordId, Property.AvailabilityStatus status);
}
