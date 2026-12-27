package com.rentHub.lease.service;

import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.lease.dto.LeaseAgreementResponse;
import com.rentHub.lease.entity.LeaseAgreement;
import com.rentHub.lease.repository.LeaseAgreementRepository;
import com.rentHub.notification.entity.NotificationType;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LeaseService {

    private static final DateTimeFormatter SIGNED_AT = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    private final LeaseAgreementRepository leaseAgreementRepository;
    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;

    @Transactional
    public LeaseAgreementResponse generate(UUID bookingId, String email) {
        Booking booking = bookingRepository.findByIdWithLock(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        assertParticipant(booking, email);
        if (booking.getBookingStatus() != Booking.BookingStatus.CONFIRMED) {
            throw new BadRequestException("Lease can only be generated for approved bookings");
        }
        LeaseAgreement agreement = leaseAgreementRepository.findByBooking_Id(bookingId)
                .orElseGet(() -> LeaseAgreement.builder().booking(booking).build());
        // Terms are frozen as soon as anyone has signed them
        if (agreement.isSignedByStudent() || agreement.isSignedByLandlord()) {
            return toResponse(agreement);
        }
        agreement.setTerms(buildTerms(booking));
        return toResponse(leaseAgreementRepository.save(agreement));
    }

    @Transactional
    public LeaseAgreementResponse sign(UUID bookingId, String email) {
        LeaseAgreement agreement = getAgreement(bookingId, email);
        Booking booking = agreement.getBooking();
        if (booking.getBookingStatus() != Booking.BookingStatus.CONFIRMED) {
            throw new BadRequestException("This booking is no longer active");
        }
        boolean isStudent = booking.getStudent().getEmail().equals(email);
        if (isStudent && !agreement.isSignedByStudent()) {
            agreement.setSignedByStudent(true);
            agreement.setStudentSignedAt(LocalDateTime.now());
            notificationService.notify(booking.getProperty().getLandlord(), "Lease signed",
                    booking.getStudent().getFullName() + " signed the lease for \""
                            + booking.getProperty().getTitle() + "\".", NotificationType.LEASE_SIGNED, booking.getId());
        } else if (!isStudent && !agreement.isSignedByLandlord()) {
            agreement.setSignedByLandlord(true);
            agreement.setLandlordSignedAt(LocalDateTime.now());
            notificationService.notify(booking.getStudent(), "Lease signed",
                    booking.getProperty().getLandlord().getFullName() + " signed the lease for \""
                            + booking.getProperty().getTitle() + "\".", NotificationType.LEASE_SIGNED, booking.getId());
        }
        return toResponse(leaseAgreementRepository.save(agreement));
    }

    @Transactional(readOnly = true)
    public LeaseAgreementResponse getByBooking(UUID bookingId, String email) {
        return toResponse(getAgreement(bookingId, email));
    }

    /** Built on request from the stored terms, so it always shows the current signatures and is never public. */
    @Transactional(readOnly = true)
    public byte[] getPdf(UUID bookingId, String email) {
        LeaseAgreement a = getAgreement(bookingId, email);
        Booking b = a.getBooking();
        String signatures = "\n\nSignatures\n"
                + "Tenant: " + b.getStudent().getFullName() + " - " + signature(a.isSignedByStudent(), a.getStudentSignedAt())
                + "\nLandlord: " + b.getProperty().getLandlord().getFullName() + " - "
                + signature(a.isSignedByLandlord(), a.getLandlordSignedAt());
        return LeasePdfGenerator.toPdfBytes("RentHub Lease Agreement", a.getTerms() + signatures);
    }

    private static String signature(boolean signed, LocalDateTime at) {
        if (!signed) return "not signed yet";
        return "signed electronically" + (at != null ? " on " + at.format(SIGNED_AT) : "");
    }

    private LeaseAgreement getAgreement(UUID bookingId, String email) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        assertParticipant(booking, email);
        return leaseAgreementRepository.findByBooking_Id(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));
    }

    private static void assertParticipant(Booking booking, String email) {
        if (!booking.getStudent().getEmail().equals(email)
                && !booking.getProperty().getLandlord().getEmail().equals(email)) {
            throw new UnauthorizedException("Not authorized for this booking");
        }
    }

    private String buildTerms(Booking b) {
        BigDecimal deposit = b.getProperty().getSecurityDeposit();
        return """
                Property: %s
                Room: %s
                Address: %s
                Landlord: %s
                Tenant: %s
                Monthly rent: Rs. %s
                Security deposit: %s
                Lease period: %s to %s (%s months)
                Generated: %s

                Terms
                1. The tenant shall pay rent by the 5th of each month.
                2. The security deposit may be withheld if the tenant leaves without 30 days notice.
                3. The tenant must not sublet without the landlord's written consent.
                4. The landlord must give between 7 and 30 days notice through RentHub to end the tenancy early.
                """.formatted(
                b.getProperty().getTitle(),
                b.getRoom() != null ? b.getRoom().getRoomLabel() : "Whole property",
                b.getProperty().getFullAddress() != null ? b.getProperty().getFullAddress() : b.getProperty().getCity(),
                b.getProperty().getLandlord().getFullName(),
                b.getStudent().getFullName(),
                b.getBookingAmount().toPlainString(),
                deposit != null ? "Rs. " + deposit.toPlainString() : "none",
                b.getMoveInDate(), b.getLeaseEndDate(), b.getDurationMonths(),
                LocalDate.now()).strip();
    }

    private LeaseAgreementResponse toResponse(LeaseAgreement a) {
        Booking b = a.getBooking();
        return LeaseAgreementResponse.builder()
                .id(a.getId())
                .bookingId(b.getId())
                .propertyId(b.getProperty().getId())
                .propertyTitle(b.getProperty().getTitle())
                .propertyAddress(b.getProperty().getFullAddress())
                .roomLabel(b.getRoom() != null ? b.getRoom().getRoomLabel() : null)
                .studentName(b.getStudent().getFullName())
                .landlordName(b.getProperty().getLandlord().getFullName())
                .startDate(b.getMoveInDate())
                .endDate(b.getLeaseEndDate())
                .monthlyRent(b.getBookingAmount())
                .securityDeposit(b.getProperty().getSecurityDeposit())
                .terms(a.getTerms())
                .signedByStudent(a.isSignedByStudent())
                .signedByLandlord(a.isSignedByLandlord())
                .studentSignedAt(a.getStudentSignedAt())
                .landlordSignedAt(a.getLandlordSignedAt())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
