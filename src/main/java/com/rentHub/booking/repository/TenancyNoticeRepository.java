package com.rentHub.booking.repository;

import com.rentHub.booking.entity.TenancyNotice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TenancyNoticeRepository extends JpaRepository<TenancyNotice, UUID> {

    Optional<TenancyNotice> findByBooking_Id(UUID bookingId);

    List<TenancyNotice> findByStatusAndVacateDateLessThanEqual(
            TenancyNotice.NoticeStatus status, LocalDate date);
}
