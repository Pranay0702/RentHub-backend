package com.rentHub.booking;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.dto.BookingRequest;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.booking.service.BookingService;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock BookingRepository bookingRepository;
    @Mock PropertyRepository propertyRepository;
    @Mock UserRepository userRepository;
    @Mock NotificationService notificationService;
    @Mock EmailService emailService;

    @InjectMocks BookingService bookingService;

    private User makeStudent() {
        return User.builder().id(1L).email("s@test.com").fullName("Student")
                .phone("0000000000").role(User.Role.STUDENT).build();
    }

    private Property makeProperty() {
        User landlord = User.builder().id(2L).email("l@test.com")
                .fullName("Landlord").phone("1111111111").role(User.Role.LANDLORD).build();
        Property p = new Property();
        p.setId(10L);
        p.setStatus(Property.PropertyStatus.AVAILABLE);
        p.setPricePerMonth(BigDecimal.valueOf(5000));
        p.setTitle("Test Property");
        p.setActive(true);
        p.setLandlord(landlord);
        return p;
    }

    @Test
    void createBooking_withAvailableProperty_succeeds() {
        User student = makeStudent();
        Property property = makeProperty();
        BookingRequest req = new BookingRequest();
        req.setPropertyId(10L);
        req.setMoveInDate(LocalDate.now().plusDays(7));
        req.setMessage("Interested");

        when(userRepository.findByEmail("s@test.com")).thenReturn(Optional.of(student));
        when(propertyRepository.findByIdWithLock(10L)).thenReturn(Optional.of(property));
        when(bookingRepository.hasApprovedBooking(10L)).thenReturn(false);
        when(bookingRepository.existsByStudentIdAndPropertyIdAndStatusNot(
                1L, 10L, Booking.BookingStatus.CANCELLED)).thenReturn(false);
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertDoesNotThrow(() -> bookingService.createBooking(req, "s@test.com"));
        verify(bookingRepository).save(any(Booking.class));
    }
}