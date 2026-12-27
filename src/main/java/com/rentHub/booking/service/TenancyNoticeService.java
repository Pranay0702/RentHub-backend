package com.rentHub.booking.service;

import com.rentHub.booking.dto.TenancyNoticeRequest;
import com.rentHub.booking.dto.TenancyNoticeResponse;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.entity.TenancyNotice;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.booking.repository.TenancyNoticeRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TenancyNoticeService {

    private final TenancyNoticeRepository noticeRepository;
    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;
    private final TenancyLifecycleService lifecycle;
    private final PropertyRepository propertyRepository;

    @Transactional
    public TenancyNoticeResponse issueNotice(UUID bookingId, TenancyNoticeRequest request, String landlordEmail) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getProperty().getLandlord().getEmail().equals(landlordEmail)) {
            throw new UnauthorizedException("Not your property");
        }
        if (booking.getBookingStatus() != Booking.BookingStatus.CONFIRMED) {
            throw new BadRequestException("Notice can only be issued for confirmed tenancies");
        }
        TenancyNotice notice = noticeRepository.findByBooking_Id(bookingId)
                .orElseGet(() -> TenancyNotice.builder().booking(booking).build());
        if (notice.getId() != null && notice.getStatus() == TenancyNotice.NoticeStatus.ACTIVE) {
            throw new BadRequestException("An active notice already exists for this booking");
        }

        int days = request.getNoticeDays();
        if (days < 7 || days > 30) {
            throw new BadRequestException("Notice period must be between 7 and 30 days");
        }

        LocalDate vacateDate = LocalDate.now().plusDays(days);
        notice.setNoticeMessage(request.getMessage().trim());
        notice.setNoticeDays(days);
        notice.setVacateDate(vacateDate);
        notice.setStatus(TenancyNotice.NoticeStatus.ACTIVE);
        TenancyNotice saved = noticeRepository.save(notice);

        String roomLabel = booking.getRoom() != null ? booking.getRoom().getRoomLabel() : "your room";
        notificationService.notifyTenancyNotice(
                booking.getStudent(),
                booking.getProperty().getTitle(),
                roomLabel,
                vacateDate,
                request.getMessage(),
                booking.getId());

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public TenancyNoticeResponse getForBooking(UUID bookingId, String userEmail) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        boolean student = booking.getStudent().getEmail().equals(userEmail);
        boolean landlord = booking.getProperty().getLandlord().getEmail().equals(userEmail);
        if (!student && !landlord) {
            throw new UnauthorizedException("Access denied");
        }
        return noticeRepository.findByBooking_Id(bookingId)
                .map(this::toResponse)
                .orElse(null);
    }

    /** The active notice of a booking, or null. */
    @Transactional(readOnly = true)
    public TenancyNoticeResponse findActiveNotice(UUID bookingId) {
        return noticeRepository.findByBooking_Id(bookingId)
                .filter(n -> n.getStatus() == TenancyNotice.NoticeStatus.ACTIVE)
                .map(this::toResponse)
                .orElse(null);
    }

    @Transactional
    public void cancelActiveNotice(Booking booking) {
        noticeRepository.findByBooking_Id(booking.getId())
                .filter(n -> n.getStatus() == TenancyNotice.NoticeStatus.ACTIVE)
                .ifPresent(n -> n.setStatus(TenancyNotice.NoticeStatus.CANCELLED));
    }

    /**
     * Ends tenancies whose vacate date or lease end has passed. Runs shortly after start-up and then hourly,
     * so a machine that was switched off overnight catches up.
     */
    @Scheduled(initialDelay = 15_000, fixedDelay = 3_600_000)
    @Transactional
    public void endDueTenancies() {
        LocalDate today = LocalDate.now();
        noticeRepository.findByStatusAndVacateDateLessThanEqual(TenancyNotice.NoticeStatus.ACTIVE, today)
                .forEach(notice -> complete(notice.getBooking()));
        bookingRepository.findByBookingStatusAndLeaseEndDateLessThanEqual(Booking.BookingStatus.CONFIRMED, today)
                .forEach(this::complete);
    }

    private void complete(Booking booking) {
        propertyRepository.findByIdWithLock(booking.getProperty().getId());
        noticeRepository.findByBooking_Id(booking.getId())
                .filter(n -> n.getStatus() == TenancyNotice.NoticeStatus.ACTIVE)
                .ifPresent(n -> n.setStatus(TenancyNotice.NoticeStatus.COMPLETED));
        if (booking.getBookingStatus() != Booking.BookingStatus.CONFIRMED) {
            return;
        }
        booking.setBookingStatus(Booking.BookingStatus.COMPLETED);
        bookingRepository.save(booking);
        lifecycle.vacate(booking);
        notificationService.notifyTenancyCompleted(
                booking.getStudent(), booking.getProperty().getTitle(), booking.getId());
    }

    private TenancyNoticeResponse toResponse(TenancyNotice n) {
        return TenancyNoticeResponse.builder()
                .id(n.getId())
                .bookingId(n.getBooking().getId())
                .message(n.getNoticeMessage())
                .noticeDays(n.getNoticeDays())
                .vacateDate(n.getVacateDate())
                .status(n.getStatus().name())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
