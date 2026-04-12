package com.rentHub.booking.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.dto.BookingRequest;
import com.rentHub.booking.dto.BookingResponse;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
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

//    @Transactional
//    public BookingResponse createBooking(BookingRequest request, String studentEmail) {
//        User student = userRepository.findByEmail(studentEmail)
//                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
//        Property property = propertyRepository.findById(request.getPropertyId())
//                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
//
//        if (property.getStatus() != Property.PropertyStatus.AVAILABLE) {
//            throw new BadRequestException("Property is not available for booking");
//        }
//        Booking booking = Booking.builder()
//                .student(student)
//                .property(property)
//                .moveInDate(request.getMoveInDate())
//                .message(request.getMessage())
//                .build();
//
//        return toResponse(bookingRepository.save(booking));
//    }

    @Transactional
    public BookingResponse createBooking(BookingRequest request, String studentEmail) {
        User student = userRepository.findByEmail(studentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Lock the property row during this transaction
        Property property = propertyRepository.findByIdWithLock(request.getPropertyId())
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));

        if (property.getStatus() != Property.PropertyStatus.AVAILABLE) {
            throw new BadRequestException("Property is not available for booking");
        }

        if (bookingRepository.hasApprovedBooking(property.getId())) {
            throw new BadRequestException("This property already has an active tenant");
        }

        // Record total amount at time of booking
        Booking booking = Booking.builder()
                .student(student).property(property)
                .moveInDate(request.getMoveInDate())
                .message(request.getMessage())
                .totalAmount(property.getPricePerMonth())
                .build();

        return toResponse(bookingRepository.save(booking));
    }

    // Modify updateStatus to auto-update property + handle REJECTED reset:
    @Transactional
    public BookingResponse updateStatus(Long bookingId, String status, String landlordEmail) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getProperty().getLandlord().getEmail().equals(landlordEmail))
            throw new UnauthorizedException("Not your property");

        Booking.BookingStatus newStatus = Booking.BookingStatus.valueOf(status.toUpperCase());
        booking.setStatus(newStatus);

        Property property = booking.getProperty();
        if (newStatus == Booking.BookingStatus.APPROVED) {
            property.setStatus(Property.PropertyStatus.RENTED);
            propertyRepository.save(property);
        } else if (newStatus == Booking.BookingStatus.REJECTED) {
            property.setStatus(Property.PropertyStatus.AVAILABLE);
            propertyRepository.save(property);
        }

        return toResponse(bookingRepository.save(booking));
    }


    public List<BookingResponse> getMyBookings(String studentEmail) {
        User student = userRepository.findByEmail(studentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return bookingRepository.findByStudentIdOrderByCreatedAtDesc(student.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    public List<BookingResponse> getBookingsForLandlord(String landlordEmail) {
        User landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return bookingRepository.findByPropertyLandlordIdOrderByCreatedAtDesc(landlord.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

//    @Transactional
//    public BookingResponse updateStatus(Long bookingId, String status, String landlordEmail) {
//        Booking booking = bookingRepository.findById(bookingId)
//                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
//
//        if (!booking.getProperty().getLandlord().getEmail().equals(landlordEmail)) {
//            throw new UnauthorizedException("Not your property");
//        }
//
//        Booking.BookingStatus newStatus;
//        try {
//            newStatus = Booking.BookingStatus.valueOf(status.toUpperCase());
//        } catch (IllegalArgumentException e) {
//            throw new BadRequestException("Invalid status: " + status);
//        }
//
//        booking.setStatus(newStatus);
//
//
//
//        return toResponse(bookingRepository.save(booking));
//    }

    @Transactional
    public BookingResponse cancelBooking(Long bookingId, String studentEmail) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getStudent().getEmail().equals(studentEmail)) {
            throw new UnauthorizedException("Not your booking");
        }

        if (booking.getStatus() == Booking.BookingStatus.APPROVED) {
            throw new BadRequestException("Cannot cancel an approved booking");
        }

        booking.setStatus(Booking.BookingStatus.CANCELLED);
        return toResponse(bookingRepository.save(booking));
    }

    private BookingResponse toResponse(Booking b) {
        return BookingResponse.builder()
                .id(b.getId())
                .studentId(b.getStudent().getId())
                .studentName(b.getStudent().getFullName())
                .studentPhone(b.getStudent().getPhone())
                .propertyId(b.getProperty().getId())
                .propertyTitle(b.getProperty().getTitle())
                .propertyAddress(b.getProperty().getAddress())
                .moveInDate(b.getMoveInDate())
                .message(b.getMessage())
                .status(b.getStatus().name())
                .createdAt(b.getCreatedAt())
                .build();
    }
}
