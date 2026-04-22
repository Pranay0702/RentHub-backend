package com.rentHub.booking.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.dto.BookingRequest;
import com.rentHub.booking.dto.BookingResponse;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import com.rentHub.shared.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;

    @Transactional
    public BookingResponse createBooking(BookingRequest request, String studentEmail) {
        User student = userRepository.findByEmail(studentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Property property = propertyRepository.findByIdWithLock(request.getPropertyId())
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));

        if (property.getStatus() != Property.PropertyStatus.AVAILABLE) {
            throw new BadRequestException("Property is not available for booking");
        }

        if (bookingRepository.hasApprovedBooking(property.getId())) {
            throw new BadRequestException("This property already has an active tenant");
        }

        if (bookingRepository.existsByStudentIdAndPropertyIdAndStatusNot(
                student.getId(), property.getId(), Booking.BookingStatus.CANCELLED)) {
            throw new BadRequestException("You have already requested this property");
        }

        Booking booking = Booking.builder()
                .student(student).property(property)
                .moveInDate(request.getMoveInDate())
                .message(request.getMessage())
                .totalAmount(property.getPricePerMonth())
                .build();

        Booking saved = bookingRepository.save(booking);

        // Notify landlord of new booking request
        notificationService.notifyBookingReceived(
                property.getLandlord(),
                student.getFullName(),
                property.getTitle(),
                saved.getId());

        return toResponse(saved);
    }

    @Transactional
    public BookingResponse updateStatus(Long bookingId, String status, String landlordEmail) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getProperty().getLandlord().getEmail().equals(landlordEmail))
            throw new UnauthorizedException("Not your property");

        Booking.BookingStatus newStatus;
        try {
            newStatus = Booking.BookingStatus.valueOf(status.toUpperCase());
        }
        catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid status: " + status);
        }
        booking.setStatus(newStatus);

        Property property = booking.getProperty();
        if (newStatus == Booking.BookingStatus.APPROVED) {
            property.setStatus(Property.PropertyStatus.RENTED);
            propertyRepository.save(property);
            notificationService.notifyBookingApproved(
                    booking.getStudent(), property.getTitle(), booking.getId());
            emailService.sendBookingConfirmation(
                    booking.getStudent().getEmail(),
                    booking.getStudent().getFullName(),
                    property.getTitle()
            );
        } else if (newStatus == Booking.BookingStatus.REJECTED) {
            property.setStatus(Property.PropertyStatus.AVAILABLE);
            propertyRepository.save(property);
            notificationService.notifyBookingRejected(
                    booking.getStudent(), property.getTitle(), booking.getId());
        }

        return toResponse(bookingRepository.save(booking));
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(String studentEmail) {
        User student = userRepository.findByEmail(studentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return bookingRepository.findByStudentIdOrderByCreatedAtDesc(student.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsForLandlord(String landlordEmail) {
        User landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return bookingRepository.findByPropertyLandlordIdOrderByCreatedAtDesc(landlord.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

//    @Transactional
//    public BookingResponse cancelBooking(Long bookingId, String studentEmail) {
//        Booking booking = bookingRepository.findById(bookingId)
//                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
//
//        if (!booking.getStudent().getEmail().equals(studentEmail))
//            throw new UnauthorizedException("Not your booking");
//
//        if (booking.getStatus() == Booking.BookingStatus.APPROVED)
//            throw new BadRequestException("Cannot cancel an approved booking. Contact your landlord.");
//
//        booking.setStatus(Booking.BookingStatus.CANCELLED);
//        if (booking.getStatus() == Booking.BookingStatus.APPROVED) {
//            Property property = booking.getProperty();
//            property.setStatus(Property.PropertyStatus.AVAILABLE);
//            propertyRepository.save(property);
//        }
////        Property property = booking.getProperty();
////        property.setStatus(Property.PropertyStatus.AVAILABLE);
////        propertyRepository.save(property);
//
//        notificationService.notifyBookingCancelled(
//                property.getLandlord(),
//                booking.getStudent().getFullName(),
//                property.getTitle(),
//                booking.getId());
//        return toResponse(bookingRepository.save(booking));
//
//    }

@Transactional
public BookingResponse cancelBooking(Long bookingId, String studentEmail) {
    Booking booking = bookingRepository.findById(bookingId)
            .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

    if (!booking.getStudent().getEmail().equals(studentEmail))
        throw new UnauthorizedException("Not your booking");

    if (booking.getStatus() == Booking.BookingStatus.APPROVED)
        throw new BadRequestException("Cannot cancel an approved booking. Contact your landlord.");

    // Capture property reference before any status changes
    Property property = booking.getProperty();

    booking.setStatus(Booking.BookingStatus.CANCELLED);

    notificationService.notifyBookingCancelled(
            property.getLandlord(),
            booking.getStudent().getFullName(),
            property.getTitle(),
            booking.getId());

    return toResponse(bookingRepository.save(booking));
}

    private BookingResponse toResponse(Booking b) {
        return BookingResponse.builder()
                .id(b.getId())
                .studentId(b.getStudent().getId())
                .studentName(b.getStudent().getFullName())
                .studentPhone(b.getStudent().getPhone())
                .studentImage(b.getStudent().getProfileImage())
                .propertyId(b.getProperty().getId())
                .propertyTitle(b.getProperty().getTitle())
                .propertyAddress(b.getProperty().getAddress())
                .propertyImage(b.getProperty().getImages().isEmpty() ? null : b.getProperty().getImages().get(0).getImageUrl())
                .moveInDate(b.getMoveInDate())
                .message(b.getMessage())
                .totalAmount(b.getTotalAmount())
                .status(b.getStatus().name())
                .createdAt(b.getCreatedAt())
                .build();
    }
}
