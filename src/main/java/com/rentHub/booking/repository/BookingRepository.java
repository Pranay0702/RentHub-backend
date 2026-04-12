package com.rentHub.booking.repository;

import com.rentHub.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import java.util.List;



@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByStudentIdOrderByCreatedAtDesc(Long studentId);
    List<Booking> findByPropertyLandlordIdOrderByCreatedAtDesc(Long landlordId);
    boolean existsByStudentIdAndPropertyIdAndStatusNot(Long studentId, Long propertyId,
                                                        Booking.BookingStatus status);
}

@Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.property.id = :propertyId AND b.status = 'APPROVED'")
boolean hasApprovedBooking(@Param("propertyId") Long propertyId);

