package com.rentHub.payment.service;

import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.entity.TenancyNotice;
import com.rentHub.booking.repository.TenancyNoticeRepository;
import com.rentHub.payment.entity.Payment.PaymentStatus;
import com.rentHub.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;

/** Works out which month of rent comes next. Months are paid in order, starting with the move-in month. */
@Component
@RequiredArgsConstructor
public class RentSchedule {

    public record Due(int month, LocalDate date) {}

    private final PaymentRepository paymentRepository;
    private final TenancyNoticeRepository noticeRepository;

    public int paidMonths(Booking booking) {
        return (int) paymentRepository.countByBooking_IdAndPaymentStatus(booking.getId(), PaymentStatus.SUCCESS);
    }

    /** Empty when the booking is not active, every month is paid, or the tenant leaves before the next one starts. */
    public Optional<Due> nextDue(Booking booking) {
        if (booking.getBookingStatus() != Booking.BookingStatus.CONFIRMED) return Optional.empty();
        int month = paidMonths(booking) + 1;
        if (booking.getDurationMonths() != null && month > booking.getDurationMonths()) return Optional.empty();
        LocalDate date = dueDate(booking, month);
        // The first month is always owed. Later ones only if the tenant is still there when they start.
        boolean leavesFirst = month > 1 && date != null && noticeRepository.findByBooking_Id(booking.getId())
                .filter(n -> n.getStatus() == TenancyNotice.NoticeStatus.ACTIVE)
                .filter(n -> !n.getVacateDate().isAfter(date))
                .isPresent();
        return leavesFirst ? Optional.empty() : Optional.of(new Due(month, date));
    }

    public static LocalDate dueDate(Booking booking, int month) {
        return booking.getMoveInDate() == null ? null : booking.getMoveInDate().plusMonths(month - 1L);
    }
}
