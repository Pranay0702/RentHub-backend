package com.rentHub.property.repository;

import com.rentHub.property.entity.PropertyTour360;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PropertyTour360Repository extends JpaRepository<PropertyTour360, UUID> {
    List<PropertyTour360> findByProperty_Id(UUID propertyId);
}
