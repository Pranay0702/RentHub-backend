package com.rentHub.property.repository;

import java.util.Collection;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.PropertyRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PropertyRoomRepository extends JpaRepository<PropertyRoom, UUID> {

    List<PropertyRoom> findByProperty_IdAndActiveTrueOrderByRoomLabelAsc(UUID propertyId);

    List<PropertyRoom> findByProperty_IdInAndActiveTrueOrderByRoomLabelAsc(Collection<UUID> propertyIds);

    long countByProperty_IdAndActiveTrueAndAvailabilityStatus(
            UUID propertyId, Property.AvailabilityStatus status);

    boolean existsByProperty_IdAndRoomLabelIgnoreCaseAndActiveTrue(UUID propertyId, String roomLabel);
}
