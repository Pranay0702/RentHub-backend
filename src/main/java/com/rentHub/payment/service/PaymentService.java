package com.rentHub.payment.service;

import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.notification.entity.NotificationType;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.payment.dto.PaymentInitiationResponse;
import com.rentHub.payment.dto.PaymentMethodResponse;
import com.rentHub.payment.dto.PaymentResponse;
import com.rentHub.payment.entity.Payment;
import com.rentHub.payment.entity.Payment.PaymentStatus;
import com.rentHub.payment.entity.PaymentMethod;
import com.rentHub.payment.gateway.EsewaGateway;
import com.rentHub.payment.gateway.PaymentGateway;
import com.rentHub.payment.gateway.PaymentGateway.Checkout;
import com.rentHub.payment.gateway.PaymentGateway.Order;
import com.rentHub.payment.gateway.PaymentGateways;
import com.rentHub.payment.repository.PaymentRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static com.rentHub.payment.entity.PaymentMethod.CASH;

/**
 * Monthly rent for approved bookings, paid one month at a time and in order.
 * <ul>
 *   <li>Online (eSewa, Khalti): paid only after the provider's own server confirms the transaction.</li>
 *   <li>Cash: stays pending until the landlord confirms receiving the money.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

    /** Leaves the student time to finish paying before the settlement job asks the provider. */
    private static final Duration SETTLE_AFTER = Duration.ofMinutes(15);
    private static final Duration SETTLE_UNTIL = Duration.ofDays(3);

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final PaymentGateways gateways;
    private final EsewaGateway esewaGateway;
    private final RentSchedule rentSchedule;
    private final TransactionTemplate transaction;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    /** The ways to pay that are switched on, online ones first. */
    public List<PaymentMethodResponse> getMethods() {
        Stream<PaymentMethodResponse> online = gateways.enabled().stream().map(g ->
                new PaymentMethodResponse(g.method().name(), g.method().getLabel(), g.isTestMode()));
        return Stream.concat(online, Stream.of(new PaymentMethodResponse(CASH.name(), "Cash", false))).toList();
    }

    public PaymentInitiationResponse initiate(UUID bookingId, Integer wantedMonth, String paymentMethod,
                                              String payerEmail) {
        PaymentMethod method = PaymentMethod.parse(paymentMethod);
        PaymentGateway gateway = method == CASH ? null : gateways.requireEnabled(method);

        // An earlier online attempt may have gone through without the browser returning. Settle it before
        // starting another one, otherwise the student could pay twice.
        record Start(int month, List<UUID> unsettled) {}
        Start start = transaction.execute(tx -> {
            Booking booking = getPayableBooking(bookingId, payerEmail);
            int month = requireNextMonth(booking, wantedMonth);
            return new Start(month, paymentRepository
                    .findByBooking_IdAndPaymentStatus(booking.getId(), PaymentStatus.PENDING).stream()
                    .filter(gateways::handles).map(Payment::getId).toList());
        });
        start.unsettled().forEach(this::settle);

        // If the earlier attempt turned out to be paid, this stops instead of charging the month after it
        record Created(PaymentResponse response, Order order) {}
        Created created = transaction.execute(tx -> {
            Booking booking = getPayableBooking(bookingId, payerEmail);
            int month = requireNextMonth(booking, start.month());
            Payment payment = method == CASH ? promiseCash(booking, month) : save(booking, month, method);
            return new Created(toResponse(payment), toOrder(payment));
        });
        return gateway == null
                ? PaymentInitiationResponse.builder().payment(created.response()).build()
                : checkout(gateway, created.response(), created.order());
    }

    /** Asks the provider for its payment page. A network call, so it runs outside a transaction. */
    private PaymentInitiationResponse checkout(PaymentGateway gateway, PaymentResponse payment, Order order) {
        String returnUrl = frontendUrl + "/payment/" + gateway.method().name().toLowerCase(Locale.ROOT);
        try {
            Checkout checkout = gateway.start(order, returnUrl);
            if (checkout.gatewayReference() != null) {
                transaction.executeWithoutResult(tx ->
                        getPayment(order.paymentId()).setGatewayReference(checkout.gatewayReference()));
            }
            return PaymentInitiationResponse.builder()
                    .payment(payment)
                    .checkoutUrl(checkout.url())
                    .formFields(checkout.formFields())
                    .build();
        } catch (RuntimeException ex) {
            transaction.executeWithoutResult(tx ->
                    getPayment(order.paymentId()).setPaymentStatus(PaymentStatus.FAILED));
            throw ex;
        }
    }

    private Payment promiseCash(Booking booking, int month) {
        return paymentRepository.findByBooking_IdAndPaymentStatus(booking.getId(), PaymentStatus.PENDING).stream()
                .filter(p -> CASH.is(p) && p.getMonthNumber() == month).findFirst()
                .orElseGet(() -> {
                    Payment payment = save(booking, month, CASH);
                    notificationService.notifyCashPaymentPending(booking.getProperty().getLandlord(),
                            booking.getStudent().getFullName(), booking.getProperty().getTitle(),
                            payment.getAmount(), payment.getId());
                    return payment;
                });
    }

    private Payment save(Booking booking, int month, PaymentMethod method) {
        return paymentRepository.save(Payment.builder()
                .booking(booking)
                .payer(booking.getStudent())
                .amount(booking.getBookingAmount())
                .monthNumber(month)
                .paymentMethod(method.name())
                .paymentStatus(PaymentStatus.PENDING)
                .transactionReference("RH-" + UUID.randomUUID())
                .build());
    }

    /** Called when eSewa sends the browser back with a signed result. */
    public PaymentResponse verifyEsewa(String base64Data, String payerEmail) {
        String reference = esewaGateway.readTransactionId(base64Data);
        return settleOwn(() -> paymentRepository.findFirstByTransactionReference(reference), payerEmail);
    }

    /** Called when Khalti sends the browser back with its payment id. */
    public PaymentResponse verifyKhalti(String pidx, String payerEmail) {
        return settleOwn(() -> paymentRepository.findFirstByGatewayReference(pidx), payerEmail);
    }

    /** Re-checks a pending online payment, e.g. after the student closed the tab or pressed cancel. */
    public PaymentResponse recheck(UUID paymentId, String payerEmail) {
        return settleOwn(() -> paymentRepository.findById(paymentId), payerEmail);
    }

    private PaymentResponse settleOwn(Supplier<Optional<Payment>> lookup, String payerEmail) {
        UUID id = transaction.execute(tx -> {
            Payment payment = lookup.get().orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
            if (!payment.getPayer().getEmail().equals(payerEmail)) {
                throw new UnauthorizedException("Not your payment");
            }
            return payment.getId();
        });
        return settle(id);
    }

    /** Online payments that were started a while ago and still have no result. */
    @Transactional(readOnly = true)
    public List<UUID> findUnsettled() {
        LocalDateTime now = LocalDateTime.now();
        return paymentRepository.findIdsStartedBetween(PaymentStatus.PENDING, gateways.methodNames(),
                now.minus(SETTLE_UNTIL), now.minus(SETTLE_AFTER));
    }

    @Transactional
    public PaymentResponse confirmCash(UUID paymentId, String landlordEmail) {
        Payment payment = getPaymentLocked(paymentId);
        if (!payment.getBooking().getProperty().getLandlord().getEmail().equals(landlordEmail)) {
            throw new UnauthorizedException("Not your property");
        }
        if (!CASH.is(payment)) {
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
        return paymentRepository.findByPayer_IdOrderByCreatedAtDesc(userRepository.getByEmail(email).getId())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getLandlordPayments(String email) {
        return paymentRepository.findByBooking_Property_Landlord_IdOrderByCreatedAtDesc(userRepository.getByEmail(email).getId())
                .stream().map(this::toResponse).toList();
    }

    /**
     * Asks the provider for the result and records it. The network call happens outside a transaction, so a slow
     * provider does not hold a database connection.
     */
    PaymentResponse settle(UUID paymentId) {
        record Current(PaymentResponse response, PaymentGateway gateway, Order order) {}
        Current current = transaction.execute(tx -> {
            Payment payment = getPayment(paymentId);
            return new Current(toResponse(payment), gateways.of(payment), toOrder(payment));
        });
        if (PaymentStatus.SUCCESS.name().equals(current.response().getPaymentStatus())) {
            return current.response();
        }
        var outcome = current.gateway().checkStatus(current.order());
        if (outcome.isEmpty()) {
            return current.response(); // unreachable: still unknown, so still pending
        }
        return transaction.execute(tx -> {
            Payment payment = getPaymentLocked(paymentId);
            switch (outcome.get()) {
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
                .filter(p -> !p.getId().equals(payment.getId()) && CASH.is(p)
                        && p.getMonthNumber().equals(payment.getMonthNumber()))
                .forEach(p -> p.setPaymentStatus(PaymentStatus.FAILED));

        String method = PaymentMethod.parse(payment.getPaymentMethod()).getLabel();
        notificationService.notify(payment.getPayer(), "Payment successful",
                "Your payment of Rs. " + payment.getAmount().toPlainString() + " via " + method
                        + " for \"" + booking.getProperty().getTitle() + "\" was received.",
                NotificationType.PAYMENT_SUCCESS, payment.getId());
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

    private Payment getPayment(UUID id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    private static Order toOrder(Payment p) {
        return new Order(p.getId(), p.getTransactionReference(), p.getGatewayReference(), p.getAmount(),
                "Rent for month " + p.getMonthNumber());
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
