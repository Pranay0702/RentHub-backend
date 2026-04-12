package com.rentHub.property.repository;

import com.rentHub.property.entity.Property;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PropertyRepository extends JpaRepository<Property, Long>, JpaSpecificationExecutor<Property> {
    List<Property> findByLandlordIdAndActiveTrue(Long landlordId);
    Page<Property> findByActiveTrueAndStatus(Property.PropertyStatus status, Pageable pageable);
}
