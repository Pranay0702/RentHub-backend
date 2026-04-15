package com.rentHub.booking.repository;

import com.rentHub.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByStudentIdOrderByCreatedAtDesc(Long studentId);
    List<Booking> findByPropertyLandlordIdOrderByCreatedAtDesc(Long landlordId);
    boolean existsByStudentIdAndPropertyIdAndStatusNot(Long studentId, Long propertyId,
                                                        Booking.BookingStatus status);
}
