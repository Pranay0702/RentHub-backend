package com.rentHub.booking.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.dto.AvailabilitySlotResponse;
import com.rentHub.booking.dto.BookingRequest;
import com.rentHub.booking.dto.BookingResponse;
import com.rentHub.booking.entity.AvailabilitySlot;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.entity.Booking.BookingStatus;
import com.rentHub.booking.repository.AvailabilitySlotRepository;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.payment.entity.Payment;
import com.rentHub.payment.repository.PaymentRepository;
import com.rentHub.payment.service.RentSchedule;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.PropertyRoom;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.repository.PropertyRoomRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import com.rentHub.shared.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Booking rules. Allowed transitions:
 * <pre>
 * PENDING   -> CONFIRMED (landlord) | REJECTED (landlord) | CANCELLED (student)
 * CONFIRMED -> CANCELLED (student)  | COMPLETED (vacate notice or lease end)
 * </pre>
 * Every change locks the property row first, so two requests can never confirm the same space.
 */
@Service
@RequiredArgsConstructor
public class BookingService {

    private static final List<BookingStatus> ACTIVE = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final BookingRepository bookingRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyRoomRepository propertyRoomRepository;
    private final UserRepository userRepository;
    private final AvailabilitySlotRepository availabilitySlotRepository;
    private final PaymentRepository paymentRepository;
    private final RentSchedule rentSchedule;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final TenancyNoticeService tenancyNoticeService;
    private final TenancyLifecycleService lifecycle;

    @Transactional
    public BookingResponse createBooking(BookingRequest request, String studentEmail) {
        User student = getUser(studentEmail);
        if (student.getRole() != User.Role.STUDENT) {
            throw new UnauthorizedException("Only students can request a booking");
        }
        Property property = lockProperty(request.getPropertyId());
        if (!property.isActive() || property.isDeleted() || property.isAdminRejected()
                || !property.getLandlord().isActive()) {
            throw new BadRequestException("This property is no longer listed");
        }
        PropertyRoom room = resolveRoom(property, request.getRoomId());
        assertVacant(property, room);
        if (bookingRepository.existsByStudent_IdAndProperty_IdAndBookingStatusIn(
                student.getId(), property.getId(), ACTIVE)) {
            throw new BadRequestException("You already have an open booking for this property");
        }
        if (availabilitySlotRepository.findByProperty_IdAndSlotDate(property.getId(), request.getMoveInDate())
                .filter(s -> s.getStatus() == AvailabilitySlot.SlotStatus.OCCUPIED).isPresent()) {
            throw new BadRequestException("The landlord is not available for move-in on that date");
        }

        int months = request.getDurationMonths() != null ? request.getDurationMonths() : 12;
        Booking booking = bookingRepository.save(Booking.builder()
                .student(student)
                .property(property)
                .room(room)
                .moveInDate(request.getMoveInDate())
                .leaseEndDate(request.getMoveInDate().plusMonths(months))
                .durationMonths(months)
                .message(request.getMessage() == null || request.getMessage().isBlank()
                        ? null : request.getMessage().trim())
                .bookingAmount(rentFor(property, room))
                .bookingStatus(BookingStatus.PENDING)
                .build());
        lifecycle.reserveMoveInDate(booking);

        notificationService.notifyBookingReceived(property.getLandlord(), student.getFullName(),
                property.getTitle() + (room != null ? " (" + room.getRoomLabel() + ")" : ""), booking.getId());
        return toResponse(booking);
    }

    @Transactional
    public BookingResponse updateStatus(UUID bookingId, String status, String landlordEmail) {
        BookingStatus target = switch (status == null ? "" : status.trim().toUpperCase(Locale.ROOT)) {
            case "APPROVED", "CONFIRMED" -> BookingStatus.CONFIRMED;
            case "REJECTED" -> BookingStatus.REJECTED;
            default -> throw new BadRequestException("A booking can only be approved or rejected");
        };
        Booking booking = lockBooking(bookingId);
        Property property = booking.getProperty();
        if (!property.getLandlord().getEmail().equals(landlordEmail)) {
            throw new UnauthorizedException("Not your property");
        }
        if (booking.getBookingStatus() != BookingStatus.PENDING) {
            throw new BadRequestException("This booking is already "
                    + booking.getBookingStatus().name().toLowerCase(Locale.ROOT));
        }
        if (target == BookingStatus.CONFIRMED) {
            confirm(booking);
        } else {
            reject(booking);
        }
        return toResponse(booking);
    }

    private void confirm(Booking booking) {
        Property property = booking.getProperty();
        assertVacant(property, booking.getRoom());
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        bookingRepository.saveAndFlush(booking);
        lifecycle.occupy(booking);

        // Everyone else who asked for the same space is told straight away
        bookingRepository.findByProperty_IdAndBookingStatus(property.getId(), BookingStatus.PENDING).stream()
                .filter(other -> !other.getId().equals(booking.getId()))
                .filter(other -> booking.getRoom() == null || other.getRoom() == null
                        || Objects.equals(other.getRoom().getId(), booking.getRoom().getId()))
                .forEach(this::reject);

        notificationService.notifyBookingApproved(booking.getStudent(), property.getTitle(), booking.getId());
        emailService.sendBookingConfirmation(
                booking.getStudent().getEmail(), booking.getStudent().getFullName(), property.getTitle());
    }

    private void reject(Booking booking) {
        booking.setBookingStatus(BookingStatus.REJECTED);
        bookingRepository.save(booking);
        lifecycle.releaseMoveInDate(booking);
        notificationService.notifyBookingRejected(
                booking.getStudent(), booking.getProperty().getTitle(), booking.getId());
    }

    @Transactional
    public BookingResponse cancelBooking(UUID bookingId, String studentEmail) {
        Booking booking = lockBooking(bookingId);
        if (!booking.getStudent().getEmail().equals(studentEmail)) {
            throw new UnauthorizedException("Not your booking");
        }
        BookingStatus previous = booking.getBookingStatus();
        if (!ACTIVE.contains(previous)) {
            throw new BadRequestException("Only pending or approved bookings can be cancelled");
        }
        booking.setBookingStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        if (previous == BookingStatus.CONFIRMED) {
            lifecycle.vacate(booking);
            tenancyNoticeService.cancelActiveNotice(booking);
            paymentRepository.findByBooking_IdAndPaymentStatus(bookingId, Payment.PaymentStatus.PENDING)
                    .forEach(p -> p.setPaymentStatus(Payment.PaymentStatus.FAILED));
        } else {
            lifecycle.releaseMoveInDate(booking);
        }
        notificationService.notifyBookingCancelled(booking.getProperty().getLandlord(),
                booking.getStudent().getFullName(), booking.getProperty().getTitle(), booking.getId());
        return toResponse(booking);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(String studentEmail) {
        return bookingRepository.findByStudent_IdOrderByCreatedAtDesc(getUser(studentEmail).getId())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsForLandlord(String landlordEmail) {
        return bookingRepository.findByProperty_Landlord_IdOrderByCreatedAtDesc(getUser(landlordEmail).getId())
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Page<BookingResponse> getAllBookingsForAdmin(int page, int size) {
        return bookingRepository.findAll(PageRequest.of(
                        Math.max(page, 0), Math.clamp(size, 1, 100), Sort.by("createdAt").descending()))
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<AvailabilitySlotResponse> getAvailability(UUID propertyId, LocalDate from, LocalDate to) {
        if (to.isBefore(from) || from.plusYears(1).isBefore(to)) {
            throw new BadRequestException("Choose a date range of up to one year");
        }
        return availabilitySlotRepository
                .findByProperty_IdAndSlotDateBetweenOrderBySlotDateAsc(propertyId, from, to).stream()
                .map(slot -> AvailabilitySlotResponse.builder()
                        .slotDate(slot.getSlotDate().toString())
                        .date(slot.getSlotDate().toString())
                        .status(slot.getStatus() != null ? slot.getStatus().name() : "AVAILABLE")
                        .build())
                .toList();
    }

    @Transactional
    public void setAvailability(UUID propertyId, LocalDate date, String status, String landlordEmail) {
        Property property = lockProperty(propertyId);
        if (!property.getLandlord().getEmail().equals(landlordEmail)) {
            throw new UnauthorizedException("Not your property");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new BadRequestException("Choose today or a later date");
        }
        AvailabilitySlot slot = lifecycle.findSlot(property, date);
        slot.setStatus(AvailabilitySlot.SlotStatus.valueOf(status.trim().toUpperCase(Locale.ROOT)));
        availabilitySlotRepository.save(slot);
    }

    private PropertyRoom resolveRoom(Property property, UUID roomId) {
        if (propertyRoomRepository.findByProperty_IdAndActiveTrueOrderByRoomLabelAsc(property.getId()).isEmpty()) {
            return null; // let as a whole
        }
        if (roomId == null) {
            throw new BadRequestException("Please select a room for this listing");
        }
        PropertyRoom room = propertyRoomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        if (!room.getProperty().getId().equals(property.getId()) || !room.isActive()) {
            throw new BadRequestException("Invalid room for this property");
        }
        return room;
    }

    private void assertVacant(Property property, PropertyRoom room) {
        if (room != null) {
            if (room.getAvailabilityStatus() != Property.AvailabilityStatus.AVAILABLE
                    || bookingRepository.existsByRoom_IdAndBookingStatusIn(
                            room.getId(), List.of(BookingStatus.CONFIRMED))) {
                throw new BadRequestException("This room is not available");
            }
        } else if (property.getAvailabilityStatus() != Property.AvailabilityStatus.AVAILABLE
                || bookingRepository.existsByProperty_IdAndBookingStatusIn(
                        property.getId(), List.of(BookingStatus.CONFIRMED))) {
            throw new BadRequestException("This property is not available");
        }
    }

    private static BigDecimal rentFor(Property property, PropertyRoom room) {
        return room != null && room.getRentAmount() != null ? room.getRentAmount() : property.getRentAmount();
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Property lockProperty(UUID id) {
        return propertyRepository.findByIdWithLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
    }

    private Booking lockBooking(UUID id) {
        lockProperty(bookingRepository.findPropertyIdByBookingId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found")));
        return bookingRepository.findByIdWithLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    private BookingResponse toResponse(Booking b) {
        Property property = b.getProperty();
        RentSchedule.Due due = rentSchedule.nextDue(b).orElse(null);
        String paymentStatus = due == null ? null : paymentRepository
                .findFirstByBooking_IdAndMonthNumberOrderByCreatedAtDesc(b.getId(), due.month())
                .map(p -> p.getPaymentStatus().name()).orElse(null);
        return BookingResponse.builder()
                .id(b.getId())
                .propertyId(property.getId())
                .roomId(b.getRoom() != null ? b.getRoom().getId() : null)
                .roomLabel(b.getRoom() != null ? b.getRoom().getRoomLabel() : null)
                .propertyTitle(property.getTitle())
                .propertyAddress(property.getFullAddress())
                .propertyImage(property.getImages().isEmpty() ? null : property.getImages().get(0).getImageUrl())
                .landlordId(property.getLandlord().getId())
                .landlordName(property.getLandlord().getFullName())
                .studentId(b.getStudent().getId())
                .studentName(b.getStudent().getFullName())
                .studentPhone(b.getStudent().getPhone())
                .studentImage(b.getStudent().getProfileImage())
                .studentVerified(b.getStudent().isVerified())
                .bookingStatus(b.getBookingStatus().name())
                .status(b.getBookingStatus().name())
                .moveInDate(b.getMoveInDate())
                .leaseEndDate(b.getLeaseEndDate())
                .durationMonths(b.getDurationMonths())
                .activeNotice(tenancyNoticeService.findActiveNotice(b.getId()))
                .bookingAmount(b.getBookingAmount())
                .totalAmount(b.getBookingAmount())
                .paidMonths(rentSchedule.paidMonths(b))
                .nextPaymentMonth(due == null ? null : due.month())
                .nextPaymentDue(due == null ? null : due.date())
                .paymentStatus(paymentStatus)
                .message(b.getMessage())
                .createdAt(b.getCreatedAt())
                .updatedAt(b.getUpdatedAt())
                .build();
    }
}
