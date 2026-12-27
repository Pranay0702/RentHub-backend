package com.rentHub.booking.repository;

import com.rentHub.booking.entity.AvailabilitySlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface AvailabilitySlotRepository extends JpaRepository<AvailabilitySlot, UUID> {
    List<AvailabilitySlot> findByProperty_IdAndSlotDateBetweenOrderBySlotDateAsc(
            UUID propertyId, LocalDate from, LocalDate to);

    java.util.Optional<AvailabilitySlot> findByProperty_IdAndSlotDate(UUID propertyId, LocalDate slotDate);
}
