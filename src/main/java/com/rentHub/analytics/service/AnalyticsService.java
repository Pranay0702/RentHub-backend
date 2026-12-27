package com.rentHub.analytics.service;

import org.springframework.cache.annotation.Cacheable;
import com.rentHub.analytics.dto.LandlordAnalyticsResponse;
import com.rentHub.analytics.dto.StudentAnalyticsResponse;
import com.rentHub.analytics.repository.PropertyViewRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.favorite.repository.FavoriteRepository;
import com.rentHub.messaging.service.MessageService;
import com.rentHub.messaging.repository.ConversationRepository;
import com.rentHub.analytics.dto.PublicStatsResponse;
import com.rentHub.auth.entity.User;
import com.rentHub.college.repository.CollegeRepository;
import com.rentHub.property.spec.PropertySpecification;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.payment.entity.Payment;
import com.rentHub.payment.repository.PaymentRepository;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final BookingRepository bookingRepository;
    private final PropertyViewRepository propertyViewRepository;
    private final ConversationRepository conversationRepository;
    private final FavoriteRepository favoriteRepository;
    private final MessageService messageService;
    private final NotificationService notificationService;
    private final PaymentRepository paymentRepository;
    private final CollegeRepository collegeRepository;

    @Transactional(readOnly = true)
    public StudentAnalyticsResponse getStudentAnalytics(String studentEmail) {
        var student = userRepository.findByEmail(studentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        var bookings = bookingRepository.findByStudent_IdOrderByCreatedAtDesc(student.getId());
        long pending = bookings.stream()
                .filter(b -> b.getBookingStatus() == Booking.BookingStatus.PENDING)
                .count();
        long confirmed = bookings.stream()
                .filter(b -> b.getBookingStatus() == Booking.BookingStatus.CONFIRMED
                        || b.getBookingStatus() == Booking.BookingStatus.COMPLETED)
                .count();

        long unread = messageService.getUnreadCount(studentEmail);

        return StudentAnalyticsResponse.builder()
                .totalBookings(bookings.size())
                .pendingBookings(pending)
                .confirmedBookings(confirmed)
                .savedProperties(favoriteRepository.countByUser_Id(student.getId()))
                .unreadMessages(unread)
                .unreadNotifications(notificationService.getUnreadCount(studentEmail))
                .build();
    }

    @Transactional(readOnly = true)
    public LandlordAnalyticsResponse getLandlordAnalytics(String landlordEmail) {
        var landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        UUID id = landlord.getId();
        long monthlyRent = bookingRepository.findByProperty_Landlord_IdOrderByCreatedAtDesc(id).stream()
                .filter(b -> b.getBookingStatus() == Booking.BookingStatus.CONFIRMED)
                .map(Booking::getBookingAmount)
                .filter(Objects::nonNull)
                .mapToLong(BigDecimal::longValue)
                .sum();
        return LandlordAnalyticsResponse.builder()
                .totalProperties(propertyRepository.countByLandlord_IdAndDeletedFalse(id))
                .activeListings(propertyRepository.countByLandlord_IdAndDeletedFalseAndActiveTrueAndAvailabilityStatus(
                        id, Property.AvailabilityStatus.AVAILABLE))
                .totalBookings(bookingRepository.countByProperty_Landlord_Id(id))
                .pendingBookings(bookingRepository.countByProperty_Landlord_IdAndBookingStatus(
                        id, Booking.BookingStatus.PENDING))
                .totalViews(propertyViewRepository.countByLandlordId(id))
                .totalInquiries(conversationRepository.countByLandlord_IdAndPropertyIsNotNull(id))
                .monthlyRent(monthlyRent)
                .receivedPayments(paymentRepository.totalForLandlord(id, Payment.PaymentStatus.SUCCESS).longValue())
                .build();
    }

    @Cacheable(value = "stats", sync = true)
    @Transactional(readOnly = true)
    public PublicStatsResponse getPublicStats() {
        return new PublicStatsResponse(
                propertyRepository.count(PropertySpecification.activeAvailable()),
                userRepository.countByRole(User.Role.STUDENT),
                userRepository.countByRole(User.Role.LANDLORD),
                collegeRepository.count());
    }
}
