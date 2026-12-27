package com.rentHub.booking;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.dto.BookingRequest;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.entity.Booking.BookingStatus;
import com.rentHub.booking.repository.AvailabilitySlotRepository;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.booking.service.BookingService;
import com.rentHub.booking.service.TenancyLifecycleService;
import com.rentHub.booking.service.TenancyNoticeService;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.payment.repository.PaymentRepository;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.repository.PropertyRoomRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.UnauthorizedException;
import com.rentHub.shared.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BookingServiceTest {

    @Mock BookingRepository bookingRepository;
    @Mock PropertyRepository propertyRepository;
    @Mock PropertyRoomRepository propertyRoomRepository;
    @Mock UserRepository userRepository;
    @Mock AvailabilitySlotRepository availabilitySlotRepository;
    @Mock PaymentRepository paymentRepository;
    @Mock com.rentHub.payment.service.RentSchedule rentSchedule;
    @Mock NotificationService notificationService;
    @Mock EmailService emailService;
    @Mock TenancyNoticeService tenancyNoticeService;
    @Mock TenancyLifecycleService lifecycle;

    @InjectMocks BookingService bookingService;

    private final User student = User.builder().id(UUID.randomUUID()).email("s@test.com")
            .fullName("Student").role(User.Role.STUDENT).build();
    private final User landlord = User.builder().id(UUID.randomUUID()).email("l@test.com")
            .fullName("Landlord").role(User.Role.LANDLORD).build();
    private Property property;

    @BeforeEach
    void setUp() {
        property = Property.builder().id(UUID.randomUUID()).title("Flat").rentAmount(new BigDecimal("5000"))
                .landlord(landlord).build();
        when(userRepository.findByEmail("s@test.com")).thenReturn(Optional.of(student));
        when(userRepository.findByEmail("l@test.com")).thenReturn(Optional.of(landlord));
        when(propertyRepository.findByIdWithLock(property.getId())).thenReturn(Optional.of(property));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private BookingRequest request() {
        BookingRequest req = new BookingRequest();
        req.setPropertyId(property.getId());
        req.setMoveInDate(LocalDate.now().plusDays(7));
        req.setDurationMonths(6);
        return req;
    }

    private Booking booking(BookingStatus status) {
        Booking b = Booking.builder().id(UUID.randomUUID()).student(student).property(property)
                .bookingAmount(property.getRentAmount()).moveInDate(LocalDate.now().plusDays(7))
                .bookingStatus(status).build();
        when(bookingRepository.findPropertyIdByBookingId(b.getId())).thenReturn(Optional.of(property.getId()));
        when(bookingRepository.findByIdWithLock(b.getId())).thenReturn(Optional.of(b));
        return b;
    }

    @Test
    void createBooking_success_isPendingAndNotifiesLandlord() {
        var response = bookingService.createBooking(request(), "s@test.com");
        assertEquals("PENDING", response.getStatus());
        assertEquals(request().getMoveInDate().plusMonths(6), response.getLeaseEndDate());
        verify(notificationService).notifyBookingReceived(eq(landlord), any(), any(), any());
    }

    @Test
    void createBooking_occupiedProperty_isRejected() {
        property.setAvailabilityStatus(Property.AvailabilityStatus.OCCUPIED);
        assertThrows(BadRequestException.class, () -> bookingService.createBooking(request(), "s@test.com"));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBooking_duplicateOpenRequest_isRejected() {
        when(bookingRepository.existsByStudent_IdAndProperty_IdAndBookingStatusIn(any(), any(), any())).thenReturn(true);
        assertThrows(BadRequestException.class, () -> bookingService.createBooking(request(), "s@test.com"));
    }

    @Test
    void createBooking_byLandlord_isForbidden() {
        assertThrows(UnauthorizedException.class, () -> bookingService.createBooking(request(), "l@test.com"));
    }

    @Test
    void approve_occupiesPropertyAndRejectsCompetingRequests() {
        Booking winner = booking(BookingStatus.PENDING);
        Booking other = booking(BookingStatus.PENDING);
        when(bookingRepository.findByProperty_IdAndBookingStatus(property.getId(), BookingStatus.PENDING))
                .thenReturn(List.of(other));
        var response = bookingService.updateStatus(winner.getId(), "APPROVED", "l@test.com");
        assertEquals("CONFIRMED", response.getStatus());
        assertEquals(BookingStatus.REJECTED, other.getBookingStatus());
        verify(lifecycle).occupy(winner);
    }

    @Test
    void reject_keepsPropertyUntouched() {
        Booking b = booking(BookingStatus.PENDING);
        assertEquals("REJECTED", bookingService.updateStatus(b.getId(), "REJECTED", "l@test.com").getStatus());
        verify(lifecycle, never()).vacate(any());
    }

    @Test
    void updateStatus_differentLandlord_isForbidden() {
        Booking b = booking(BookingStatus.PENDING);
        assertThrows(UnauthorizedException.class,
                () -> bookingService.updateStatus(b.getId(), "APPROVED", "other@test.com"));
        assertEquals(BookingStatus.PENDING, b.getBookingStatus());
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = "PENDING", mode = EnumSource.Mode.EXCLUDE)
    void updateStatus_onlyPendingBookingsCanBeDecided(BookingStatus status) {
        Booking b = booking(status);
        assertThrows(BadRequestException.class,
                () -> bookingService.updateStatus(b.getId(), "APPROVED", "l@test.com"));
    }

    @Test
    void cancel_approvedBooking_freesTheProperty() {
        Booking b = booking(BookingStatus.CONFIRMED);
        assertEquals("CANCELLED", bookingService.cancelBooking(b.getId(), "s@test.com").getStatus());
        verify(lifecycle).vacate(b);
    }

    @Test
    void cancel_finishedBooking_isRejected() {
        Booking b = booking(BookingStatus.COMPLETED);
        assertThrows(BadRequestException.class, () -> bookingService.cancelBooking(b.getId(), "s@test.com"));
    }
}
