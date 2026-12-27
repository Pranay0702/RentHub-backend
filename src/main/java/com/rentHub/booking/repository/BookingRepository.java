package com.rentHub.booking.repository;

import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.entity.Booking.BookingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BookingRepository extends JpaRepository<Booking, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdWithLock(@Param("id") UUID id);

    /** Lets a service lock the property before it loads the booking (one lock order everywhere). */
    @Query("SELECT b.property.id FROM Booking b WHERE b.id = :id")
    Optional<UUID> findPropertyIdByBookingId(@Param("id") UUID id);

    List<Booking> findByStudent_IdOrderByCreatedAtDesc(UUID studentId);

    List<Booking> findByProperty_Landlord_IdOrderByCreatedAtDesc(UUID landlordId);

    List<Booking> findByProperty_IdAndBookingStatus(UUID propertyId, BookingStatus status);

    List<Booking> findByBookingStatusAndLeaseEndDateLessThanEqual(BookingStatus status, LocalDate date);

    boolean existsByStudent_IdAndProperty_IdAndBookingStatusIn(
            UUID studentId, UUID propertyId, Collection<BookingStatus> statuses);

    boolean existsByStudent_IdAndProperty_Id(UUID studentId, UUID propertyId);

    boolean existsByStudent_IdAndProperty_Landlord_Id(UUID studentId, UUID landlordId);

    boolean existsByProperty_IdAndBookingStatusIn(UUID propertyId, Collection<BookingStatus> statuses);

    boolean existsByProperty_IdAndRoomIsNullAndBookingStatusIn(UUID propertyId, Collection<BookingStatus> statuses);

    boolean existsByRoom_IdAndBookingStatusIn(UUID roomId, Collection<BookingStatus> statuses);

    boolean existsByProperty_IdAndMoveInDateAndBookingStatusIn(
            UUID propertyId, LocalDate moveInDate, Collection<BookingStatus> statuses);

    long countByStudent_Id(UUID studentId);

    long countByProperty_Landlord_Id(UUID landlordId);

    long countByProperty_Landlord_IdAndBookingStatus(UUID landlordId, BookingStatus status);

    List<Booking> findByBookingStatus(Booking.BookingStatus status);

    @Modifying
    @Query("UPDATE Booking b SET b.rentRemindedFor = :dueDate WHERE b.id = :id")
    void markRentReminded(@Param("id") UUID id, @Param("dueDate") LocalDate dueDate);
}
