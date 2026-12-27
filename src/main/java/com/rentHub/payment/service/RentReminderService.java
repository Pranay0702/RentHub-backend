package com.rentHub.payment.service;

import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Tells tenants once per month that rent is coming up. */
@Service
@RequiredArgsConstructor
public class RentReminderService {

    static final int DAYS_BEFORE = 3;

    private final BookingRepository bookingRepository;
    private final RentSchedule rentSchedule;
    private final NotificationService notificationService;

    /** Runs hourly so a machine that was switched off overnight catches up. */
    @Scheduled(initialDelay = 30_000, fixedDelay = 3_600_000)
    @Transactional
    public void remindTenants() {
        LocalDate limit = LocalDate.now().plusDays(DAYS_BEFORE);
        for (Booking booking : bookingRepository.findByBookingStatus(Booking.BookingStatus.CONFIRMED)) {
            rentSchedule.nextDue(booking)
                    .filter(due -> due.date() != null && !due.date().isAfter(limit))
                    .filter(due -> !due.date().equals(booking.getRentRemindedFor()))
                    .ifPresent(due -> {
                        // Only this column is written, so a status change made meanwhile is never overwritten
                        bookingRepository.markRentReminded(booking.getId(), due.date());
                        notificationService.notifyRentDue(booking.getStudent(), booking.getProperty().getTitle(),
                                booking.getBookingAmount(), due.month(), due.date(), booking.getId());
                    });
        }
    }
}
