package com.rentHub.payment;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.entity.TenancyNotice;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.booking.repository.TenancyNoticeRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.payment.entity.Payment;
import com.rentHub.payment.entity.Payment.PaymentStatus;
import com.rentHub.payment.entity.PaymentMethod;
import com.rentHub.payment.gateway.EsewaGateway;
import com.rentHub.payment.gateway.KhaltiGateway;
import com.rentHub.payment.gateway.PaymentGateway.Checkout;
import com.rentHub.payment.gateway.PaymentGateway.Outcome;
import com.rentHub.payment.gateway.PaymentGateways;
import com.rentHub.payment.repository.PaymentRepository;
import com.rentHub.payment.service.PaymentService;
import com.rentHub.payment.service.RentSchedule;
import com.rentHub.property.entity.Property;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceTest {

    @Mock PaymentRepository paymentRepository;
    @Mock BookingRepository bookingRepository;
    @Mock UserRepository userRepository;
    @Mock NotificationService notificationService;
    @Mock EsewaGateway gateway;
    @Mock KhaltiGateway khalti;
    @Mock TenancyNoticeRepository noticeRepository;
    @Mock PlatformTransactionManager transactionManager;

    private PaymentService service;
    private Booking booking;
    private Payment saved;

    @BeforeEach
    void setUp() {
        when(gateway.method()).thenReturn(PaymentMethod.ESEWA);
        when(gateway.isEnabled()).thenReturn(true);
        when(khalti.method()).thenReturn(PaymentMethod.KHALTI);
        when(khalti.isEnabled()).thenReturn(true);
        service = new PaymentService(paymentRepository, bookingRepository, userRepository, notificationService,
                new PaymentGateways(List.of(khalti, gateway)), gateway, new RentSchedule(paymentRepository, noticeRepository), new TransactionTemplate(transactionManager));
        User student = User.builder().email("s@t.com").fullName("S").build();
        User landlord = User.builder().email("l@t.com").fullName("L").build();
        booking = Booking.builder().id(UUID.randomUUID()).student(student).bookingAmount(new BigDecimal("6500"))
                .property(Property.builder().title("Flat").landlord(landlord).build())
                .moveInDate(LocalDate.of(2027, 1, 31)).durationMonths(3)
                .bookingStatus(Booking.BookingStatus.CONFIRMED).build();
        when(bookingRepository.findByIdWithLock(booking.getId())).thenReturn(Optional.of(booking));
        when(paymentRepository.save(any())).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            if (p.getId() == null) p.setId(UUID.randomUUID());
            when(paymentRepository.findById(p.getId())).thenReturn(Optional.of(p));
            saved = p;
            return p;
        });
    }

    private Payment pending(String method) {
        Payment p = Payment.builder().id(UUID.randomUUID()).booking(booking).payer(booking.getStudent())
                .amount(booking.getBookingAmount()).paymentMethod(method).transactionReference("RH-1").build();
        when(paymentRepository.findById(p.getId())).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void cash_staysPendingUntilTheLandlordConfirms() {
        assertEquals("PENDING", service.initiate(booking.getId(), null, "CASH", "s@t.com").getPayment().getPaymentStatus());
        Payment p = pending("CASH");
        assertEquals("SUCCESS", service.confirmCash(p.getId(), "l@t.com").getPaymentStatus());
        assertNotNull(p.getPaidAt());
    }

    @Test
    void cash_studentCannotConfirmTheirOwnPayment() {
        Payment p = pending("CASH");
        assertThrows(UnauthorizedException.class, () -> service.confirmCash(p.getId(), "s@t.com"));
        assertEquals(PaymentStatus.PENDING, p.getPaymentStatus());
    }

    @Test
    void esewa_isPaidOnlyWhenTheGatewaySaysSo() {
        Payment p = pending("ESEWA");
        when(gateway.checkStatus(any())).thenReturn(Optional.of(Outcome.PENDING));
        assertEquals("PENDING", service.recheck(p.getId(), "s@t.com").getPaymentStatus());
        when(gateway.checkStatus(any())).thenReturn(Optional.of(Outcome.PAID));
        assertEquals("SUCCESS", service.recheck(p.getId(), "s@t.com").getPaymentStatus());
    }

    /** Reading first would let a second confirmation act on a stale "pending" status. */
    @Test
    void settling_locksTheBookingBeforeReadingThePayment() {
        Payment p = pending("CASH");
        when(paymentRepository.findBookingIdById(p.getId())).thenReturn(Optional.of(booking.getId()));
        service.confirmCash(p.getId(), "l@t.com");
        var order = inOrder(bookingRepository, paymentRepository);
        order.verify(bookingRepository).findByIdWithLock(booking.getId());
        order.verify(paymentRepository).findById(p.getId());
    }

    @Test
    void esewa_unreachableGateway_keepsPaymentPending() {
        Payment p = pending("ESEWA");
        when(gateway.checkStatus(any())).thenReturn(Optional.empty());
        assertEquals("PENDING", service.recheck(p.getId(), "s@t.com").getPaymentStatus());
    }

    private void paid(long months) {
        when(paymentRepository.countByBooking_IdAndPaymentStatus(booking.getId(), PaymentStatus.SUCCESS)).thenReturn(months);
    }

    @Test
    void initiate_chargesTheNextUnpaidMonth() {
        paid(1);
        var payment = service.initiate(booking.getId(), 2, "CASH", "s@t.com").getPayment();
        assertEquals(2, payment.getMonthNumber());
        assertEquals(LocalDate.of(2027, 2, 28), payment.getDueDate());
        assertThrows(BadRequestException.class, () -> service.initiate(booking.getId(), 1, "CASH", "s@t.com"));
        assertThrows(BadRequestException.class, () -> service.initiate(booking.getId(), 3, "CASH", "s@t.com"));
    }

    @Test
    void initiate_everyMonthPaidOrUnapprovedBooking_isRejected() {
        paid(3);
        assertThrows(BadRequestException.class, () -> service.initiate(booking.getId(), null, "CASH", "s@t.com"));
        paid(0);
        booking.setBookingStatus(Booking.BookingStatus.PENDING);
        assertThrows(BadRequestException.class, () -> service.initiate(booking.getId(), null, "ESEWA", "s@t.com"));
    }

    /** The student paid month 1 at eSewa but closed the tab. Pressing pay again must not charge month 2. */
    @Test
    void initiate_earlierAttemptWasPaid_doesNotChargeTheNextMonth() {
        Payment earlier = pending("ESEWA");
        when(paymentRepository.findByBooking_IdAndPaymentStatus(booking.getId(), PaymentStatus.PENDING)).thenReturn(List.of(earlier));
        when(gateway.checkStatus(any())).thenAnswer(i -> {
            paid(1);
            return Optional.of(Outcome.PAID);
        });
        assertThrows(BadRequestException.class, () -> service.initiate(booking.getId(), null, "ESEWA", "s@t.com"));
        assertEquals(PaymentStatus.SUCCESS, earlier.getPaymentStatus());
        verify(gateway, never()).start(any(), any());
    }

    @Test
    void nothingIsOwedForMonthsAfterTheVacateDate() {
        paid(1);
        when(noticeRepository.findByBooking_Id(booking.getId())).thenReturn(Optional.of(
                TenancyNotice.builder().vacateDate(LocalDate.of(2027, 2, 20)).status(TenancyNotice.NoticeStatus.ACTIVE).build()));
        assertTrue(new RentSchedule(paymentRepository, noticeRepository).nextDue(booking).isEmpty());
    }

    @Test
    void khalti_remembersItsPaymentIdAndSettlesByIt() {
        when(khalti.start(any(), any())).thenReturn(new Checkout("https://pay", null, "PIDX"));
        var started = service.initiate(booking.getId(), null, "khalti", "s@t.com");
        assertEquals("https://pay", started.getCheckoutUrl());
        assertEquals("PIDX", saved.getGatewayReference());

        when(paymentRepository.findFirstByGatewayReference("PIDX")).thenReturn(Optional.of(saved));
        when(khalti.checkStatus(argThat(o -> "PIDX".equals(o.gatewayReference())))).thenReturn(Optional.of(Outcome.PAID));
        assertThrows(UnauthorizedException.class, () -> service.verifyKhalti("PIDX", "other@t.com"));
        assertEquals("SUCCESS", service.verifyKhalti("PIDX", "s@t.com").getPaymentStatus());
        verify(gateway, never()).checkStatus(any());
    }

    @Test
    void khalti_cannotStart_leavesNoOpenPayment() {
        when(khalti.start(any(), any())).thenThrow(new BadRequestException("down"));
        assertThrows(BadRequestException.class, () -> service.initiate(booking.getId(), null, "KHALTI", "s@t.com"));
        assertEquals(PaymentStatus.FAILED, saved.getPaymentStatus());
    }

    @Test
    void switchedOffOrUnknownMethod_isNotOfferedOrAccepted() {
        when(khalti.isEnabled()).thenReturn(false);
        assertEquals(List.of("ESEWA", "CASH"), service.getMethods().stream().map(m -> m.method()).toList());
        assertThrows(BadRequestException.class, () -> service.initiate(booking.getId(), null, "KHALTI", "s@t.com"));
        assertThrows(BadRequestException.class, () -> service.initiate(booking.getId(), null, "CARD", "s@t.com"));
        assertNull(saved);
    }

    @Test
    void cashPayment_cannotBeCheckedOnline() {
        Payment p = pending("CASH");
        assertThrows(BadRequestException.class, () -> service.recheck(p.getId(), "s@t.com"));
    }
}
