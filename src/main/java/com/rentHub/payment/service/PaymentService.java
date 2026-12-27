package com.rentHub.payment.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.payment.dto.PaymentInitiationResponse;
import com.rentHub.payment.dto.PaymentResponse;
import com.rentHub.payment.entity.Payment;
import com.rentHub.payment.entity.Payment.PaymentStatus;
import com.rentHub.payment.gateway.EsewaGateway;
import com.rentHub.payment.repository.PaymentRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Monthly rent for approved bookings, paid one month at a time and in order.
 * <ul>
 *   <li>ESEWA: paid only after eSewa's own server confirms the transaction.</li>
 *   <li>CASH: stays pending until the landlord confirms receiving the money.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

    public static final String CASH = "CASH";
    public static final String ESEWA = "ESEWA";

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final EsewaGateway esewaGateway;
    private final RentSchedule rentSchedule;
    private final TransactionTemplate transaction;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    public PaymentInitiationResponse initiate(UUID bookingId, Integer wantedMonth, String paymentMethod,
                                              String payerEmail) {
        String method = paymentMethod.trim().toUpperCase(Locale.ROOT);
        if (!CASH.equals(method) && !ESEWA.equals(method)) {
            throw new BadRequestException("Choose cash or eSewa");
        }
        String formUrl = ESEWA.equals(method) ? esewaGateway.formUrl() : null;

        // An earlier eSewa attempt may have gone through without the browser returning. Settle it before
        // starting another one, otherwise the student could pay twice.
        record Start(int month, List<UUID> unsettled) {}
        Start start = transaction.execute(tx -> {
            Booking booking = getPayableBooking(bookingId, payerEmail);
            int month = requireNextMonth(booking, wantedMonth);
            return new Start(month, paymentRepository.findByBooking_IdAndPaymentStatus(booking.getId(), PaymentStatus.PENDING).stream()
                    .filter(p -> ESEWA.equals(p.getPaymentMethod())).map(Payment::getId).toList());
        });
        start.unsettled().forEach(this::settleEsewa);

        return transaction.execute(tx -> {
            Booking booking = getPayableBooking(bookingId, payerEmail);
            // If the earlier attempt turned out to be paid, stop here instead of charging the month after it
            int month = requireNextMonth(booking, start.month());
            Payment payment = CASH.equals(method)
                    ? paymentRepository.findByBooking_IdAndPaymentStatus(bookingId, PaymentStatus.PENDING).stream()
                            .filter(p -> CASH.equals(p.getPaymentMethod()) && p.getMonthNumber() == month).findFirst().orElse(null)
                    : null;
            if (payment == null) {
                payment = paymentRepository.save(Payment.builder()
                        .booking(booking)
                        .payer(booking.getStudent())
                        .amount(booking.getBookingAmount())
                        .monthNumber(month)
                        .paymentMethod(method)
                        .paymentStatus(PaymentStatus.PENDING)
                        .transactionReference("RH-" + UUID.randomUUID())
                        .build());
                if (CASH.equals(method)) {
                    notificationService.notifyCashPaymentPending(booking.getProperty().getLandlord(),
                            booking.getStudent().getFullName(), booking.getProperty().getTitle(),
                            payment.getAmount(), payment.getId());
                }
            }
            return PaymentInitiationResponse.builder()
                    .payment(toResponse(payment))
                    .formUrl(formUrl)
                    .formFields(formUrl == null ? null : esewaGateway.buildForm(
                            payment.getAmount(), payment.getTransactionReference(),
                            frontendUrl + "/payment/esewa/success",
                            frontendUrl + "/payment/esewa/failure?payment=" + payment.getId()))
                    .build();
        });
    }

    /** Called when eSewa sends the browser back with a signed result. */
    public PaymentResponse verifyEsewa(String base64Data, String payerEmail) {
        String transactionId = esewaGateway.readTransactionId(base64Data);
        UUID paymentId = transaction.execute(tx -> {
            Payment payment = paymentRepository.findFirstByTransactionReference(transactionId)
                    .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
            assertPayer(payment, payerEmail);
            return payment.getId();
        });
        return settleEsewa(paymentId);
    }

    /** Re-checks a pending eSewa payment, e.g. after the student closed the tab or pressed cancel. */
    public PaymentResponse recheckEsewa(UUID paymentId, String payerEmail) {
        transaction.executeWithoutResult(tx -> {
            Payment payment = getPayment(paymentId);
            assertPayer(payment, payerEmail);
            if (!ESEWA.equals(payment.getPaymentMethod())) {
                throw new BadRequestException("This is not an eSewa payment");
            }
        });
        return settleEsewa(paymentId);
    }

    @Transactional
    public PaymentResponse confirmCash(UUID paymentId, String landlordEmail) {
        Payment payment = getPaymentLocked(paymentId);
        if (!payment.getBooking().getProperty().getLandlord().getEmail().equals(landlordEmail)) {
            throw new UnauthorizedException("Not your property");
        }
        if (!CASH.equals(payment.getPaymentMethod())) {
            throw new BadRequestException("Only cash payments are confirmed by hand");
        }
        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new BadRequestException("This payment is already settled");
        }
        markPaid(payment);
        return toResponse(payment);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getMyPayments(String email) {
        return paymentRepository.findByPayer_IdOrderByCreatedAtDesc(getUser(email).getId())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getLandlordPayments(String email) {
        return paymentRepository.findByBooking_Property_Landlord_IdOrderByCreatedAtDesc(getUser(email).getId())
                .stream().map(this::toResponse).toList();
    }

    /** The network call happens outside a transaction so a slow gateway does not hold a database connection. */
    private PaymentResponse settleEsewa(UUID paymentId) {
        PaymentResponse current = transaction.execute(tx -> toResponse(getPayment(paymentId)));
        if (PaymentStatus.SUCCESS.name().equals(current.getPaymentStatus())) {
            return current;
        }
        var result = esewaGateway.checkStatus(current.getTransactionReference(), current.getAmount());
        if (result.isEmpty()) {
            return current; // unreachable: still unknown, so still pending
        }
        return transaction.execute(tx -> {
            Payment payment = getPaymentLocked(paymentId);
            switch (result.get().outcome()) {
                case PAID -> {
                    if (payment.getPaymentStatus() != PaymentStatus.SUCCESS) markPaid(payment);
                }
                case FAILED -> {
                    if (payment.getPaymentStatus() == PaymentStatus.PENDING) {
                        payment.setPaymentStatus(PaymentStatus.FAILED);
                    }
                }
                case PENDING -> { }
            }
            return toResponse(payment);
        });
    }

    /**
     * Locks the booking before reading the payment. The other way round, two confirmations arriving together
     * (e.g. a page refresh) would both see it as pending, and the second would be refused as a double payment.
     */
    private Payment getPaymentLocked(UUID paymentId) {
        paymentRepository.findBookingIdById(paymentId).ifPresent(bookingRepository::findByIdWithLock);
        return getPayment(paymentId);
    }

    private void markPaid(Payment payment) {
        Booking booking = payment.getBooking();
        if (paymentRepository.existsByBooking_IdAndMonthNumberAndPaymentStatus(
                booking.getId(), payment.getMonthNumber(), PaymentStatus.SUCCESS)) {
            throw new BadRequestException("This month has already been paid. Contact support for a refund.");
        }
        payment.setPaymentStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(LocalDateTime.now());
        paymentRepository.save(payment);
        // Any other open cash promise for the same month is obsolete
        paymentRepository.findByBooking_IdAndPaymentStatus(booking.getId(), PaymentStatus.PENDING).stream()
                .filter(p -> !p.getId().equals(payment.getId()) && CASH.equals(p.getPaymentMethod())
                        && p.getMonthNumber().equals(payment.getMonthNumber()))
                .forEach(p -> p.setPaymentStatus(PaymentStatus.FAILED));

        String method = ESEWA.equals(payment.getPaymentMethod()) ? "eSewa" : "cash";
        notificationService.notify(payment.getPayer(), "Payment successful",
                "Your payment of Rs. " + payment.getAmount().toPlainString() + " via " + method
                        + " for \"" + booking.getProperty().getTitle() + "\" was received.",
                "PAYMENT_SUCCESS", payment.getId());
        notificationService.notifyPaymentReceived(booking.getProperty().getLandlord(),
                payment.getPayer().getFullName(), booking.getProperty().getTitle(),
                payment.getAmount(), method, payment.getId());
    }

    private Booking getPayableBooking(UUID bookingId, String payerEmail) {
        Booking booking = bookingRepository.findByIdWithLock(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (!booking.getStudent().getEmail().equals(payerEmail)) {
            throw new UnauthorizedException("Only the student can pay for this booking");
        }
        if (booking.getBookingStatus() != Booking.BookingStatus.CONFIRMED) {
            throw new BadRequestException("Booking must be approved before payment");
        }
        return booking;
    }

    private int requireNextMonth(Booking booking, Integer wantedMonth) {
        int next = rentSchedule.nextDue(booking).map(RentSchedule.Due::month)
                .orElseThrow(() -> new BadRequestException("All the rent for this booking has been paid"));
        if (wantedMonth != null && wantedMonth < next) {
            throw new BadRequestException("Month " + wantedMonth + " has already been paid");
        }
        if (wantedMonth != null && wantedMonth > next) {
            throw new BadRequestException("Pay month " + next + " first");
        }
        return next;
    }

    private void assertPayer(Payment payment, String email) {
        if (!payment.getPayer().getEmail().equals(email)) {
            throw new UnauthorizedException("Not your payment");
        }
    }

    private Payment getPayment(UUID id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private PaymentResponse toResponse(Payment p) {
        return PaymentResponse.builder()
                .id(p.getId())
                .bookingId(p.getBooking().getId())
                .propertyTitle(p.getBooking().getProperty().getTitle())
                .payerName(p.getPayer().getFullName())
                .monthNumber(p.getMonthNumber())
                .dueDate(RentSchedule.dueDate(p.getBooking(), p.getMonthNumber()))
                .amount(p.getAmount())
                .paymentMethod(p.getPaymentMethod())
                .paymentStatus(p.getPaymentStatus().name())
                .transactionReference(p.getTransactionReference())
                .paidAt(p.getPaidAt())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
