package com.rentHub.booking.repository;

import com.rentHub.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import java.util.List;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByStudentIdOrderByCreatedAtDesc(Long studentId);
    List<Booking> findByPropertyLandlordIdOrderByCreatedAtDesc(Long landlordId);
    List<Booking> findByPropertyIdAndStatus(Long propertyId, Booking.BookingStatus status);
    boolean existsByStudentIdAndPropertyIdAndStatusNot(Long studentId, Long propertyId,
                                                        Booking.BookingStatus status);
    boolean existsByStudentIdAndPropertyId(Long studentId, Long propertyId);


    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.property.id = :propertyId AND b.status = 'APPROVED'")
    boolean hasApprovedBooking(@Param("propertyId") Long propertyId);

}
