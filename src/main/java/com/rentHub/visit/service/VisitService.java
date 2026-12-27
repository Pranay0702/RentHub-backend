package com.rentHub.visit.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.PropertyImage;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import com.rentHub.shared.service.EmailService;
import com.rentHub.shared.util.NepalTime;
import com.rentHub.visit.dto.VisitRequest;
import com.rentHub.visit.dto.VisitResponse;
import com.rentHub.visit.dto.VisitUpdateRequest;
import com.rentHub.visit.entity.PropertyVisit;
import com.rentHub.visit.entity.VisitStatus;
import com.rentHub.visit.repository.PropertyVisitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Viewing a home before renting it. Allowed changes:
 * <pre>
 * REQUESTED -> ACCEPTED | DECLINED | PROPOSED (landlord) | CANCELLED (student)
 * PROPOSED  -> ACCEPTED (student) | PROPOSED (landlord, another time) | CANCELLED (either)
 * ACCEPTED  -> PROPOSED (landlord, another time) | CANCELLED (either)
 * </pre>
 * Once the time has passed, {@link VisitJob} turns ACCEPTED into COMPLETED and the others into EXPIRED.
 */
@Service
@RequiredArgsConstructor
public class VisitService {

    private static final Duration SHORTEST_NOTICE = Duration.ofHours(2);
    private static final Duration LONGEST_NOTICE = Duration.ofDays(60);
    private static final LocalTime EARLIEST = LocalTime.of(7, 0);
    private static final LocalTime LATEST = LocalTime.of(19, 0);

    private final PropertyVisitRepository visitRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final Clock clock;

    @Transactional
    public VisitResponse request(VisitRequest request, String studentEmail) {
        User student = userRepository.getByEmail(studentEmail);
        Property property = propertyRepository.findById(request.getPropertyId())
                .filter(p -> p.isActive() && !p.isDeleted() && !p.isAdminRejected() && p.getLandlord().isActive())
                .orElseThrow(() -> new ResourceNotFoundException("This home is no longer listed"));
        if (property.getAvailabilityStatus() != Property.AvailabilityStatus.AVAILABLE) {
            throw new BadRequestException("This home is already rented");
        }
        assertUsableTime(request.getVisitAt());
        closePast();
        if (visitRepository.existsByProperty_IdAndStudent_IdAndStatusInAndVisitAtAfter(
                property.getId(), student.getId(), VisitStatus.OPEN, clock.instant())) {
            throw new BadRequestException("You already have a visit planned for this home");
        }
        PropertyVisit visit = visitRepository.save(PropertyVisit.builder()
                .property(property)
                .student(student)
                .visitAt(request.getVisitAt())
                .studentNote(trimmed(request.getNote()))
                .build());
        tell(property.getLandlord(), visit, "New visit request",
                student.getFullName() + " would like to see \"" + property.getTitle() + "\" on " + time(visit) + ".");
        return toResponse(visit, student);
    }

    @Transactional
    public VisitResponse update(UUID id, VisitUpdateRequest request, String email) {
        PropertyVisit visit = visitRepository.findByIdWithLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Visit not found"));
        User student = visit.getStudent();
        User landlord = visit.getProperty().getLandlord();
        boolean byLandlord = landlord.getEmail().equals(email);
        if (!byLandlord && !student.getEmail().equals(email)) {
            throw new UnauthorizedException("Not your visit");
        }
        if (!visit.getStatus().isOpen()) {
            throw new BadRequestException("This visit is already closed");
        }
        boolean passed = !visit.getVisitAt().isAfter(clock.instant());
        if (passed && request.getStatus() != VisitStatus.PROPOSED) {
            throw new BadRequestException("The time of this visit has passed");
        }

        switch (request.getStatus()) {
            case ACCEPTED -> accept(visit, byLandlord);
            case DECLINED -> decline(visit, byLandlord, request.getNote());
            case PROPOSED -> propose(visit, byLandlord, request.getVisitAt(), request.getNote());
            case CANCELLED -> cancel(visit, byLandlord);
            default -> throw new BadRequestException("A visit can be accepted, declined, moved or cancelled");
        }
        return toResponse(visit, byLandlord ? landlord : student);
    }

    private void accept(PropertyVisit visit, boolean byLandlord) {
        VisitStatus waitingForMe = byLandlord ? VisitStatus.REQUESTED : VisitStatus.PROPOSED;
        if (visit.getStatus() != waitingForMe) {
            throw new BadRequestException("There is nothing for you to accept");
        }
        visit.setStatus(VisitStatus.ACCEPTED);
        tell(byLandlord ? visit.getStudent() : visit.getProperty().getLandlord(), visit, "Visit confirmed",
                "The visit to \"" + visit.getProperty().getTitle() + "\" on " + time(visit) + " is confirmed.");
    }

    private void decline(PropertyVisit visit, boolean byLandlord, String note) {
        if (!byLandlord || visit.getStatus() != VisitStatus.REQUESTED) {
            throw new BadRequestException("Only the landlord can decline a new request");
        }
        visit.setStatus(VisitStatus.DECLINED);
        visit.setLandlordNote(trimmed(note));
        tell(visit.getStudent(), visit, "Visit declined",
                "Your visit to \"" + visit.getProperty().getTitle() + "\" on " + time(visit) + " was declined."
                        + reason(visit));
    }

    private void propose(PropertyVisit visit, boolean byLandlord, Instant newTime, String note) {
        if (!byLandlord) {
            throw new BadRequestException("Only the landlord can suggest another time");
        }
        if (newTime == null) {
            throw new BadRequestException("Choose a date and time");
        }
        if (newTime.equals(visit.getVisitAt())) {
            throw new BadRequestException("Choose a different time");
        }
        assertUsableTime(newTime);
        visit.setStatus(VisitStatus.PROPOSED);
        visit.setVisitAt(newTime);
        visit.setReminded(false);
        visit.setLandlordNote(trimmed(note));
        tell(visit.getStudent(), visit, "Another time suggested",
                "The landlord of \"" + visit.getProperty().getTitle() + "\" suggests " + time(visit)
                        + " for your visit." + reason(visit));
    }

    private void cancel(PropertyVisit visit, boolean byLandlord) {
        if (byLandlord && visit.getStatus() == VisitStatus.REQUESTED) {
            throw new BadRequestException("Decline this request instead");
        }
        visit.setStatus(VisitStatus.CANCELLED);
        User other = byLandlord ? visit.getStudent() : visit.getProperty().getLandlord();
        tell(other, visit, "Visit cancelled", (byLandlord ? "The landlord" : visit.getStudent().getFullName())
                + " cancelled the visit to \"" + visit.getProperty().getTitle() + "\" on " + time(visit) + ".");
    }

    /** The listing was removed, so nobody should turn up. */
    @Transactional
    public void cancelAllFor(Property property) {
        for (PropertyVisit visit : visitRepository.findByProperty_IdAndStatusIn(property.getId(), VisitStatus.OPEN)) {
            visit.setStatus(VisitStatus.CANCELLED);
            tell(visit.getStudent(), visit, "Visit cancelled",
                    "\"" + property.getTitle() + "\" is no longer listed, so your visit on " + time(visit)
                            + " is cancelled.");
        }
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> getForStudent(String email) {
        User student = userRepository.getByEmail(email);
        return visitRepository.findByStudent_IdOrderByVisitAtDesc(student.getId())
                .stream().map(v -> toResponse(v, student)).toList();
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> getForLandlord(String email) {
        User landlord = userRepository.getByEmail(email);
        return visitRepository.findByProperty_Landlord_IdOrderByVisitAtDesc(landlord.getId())
                .stream().map(v -> toResponse(v, landlord)).toList();
    }

    @Transactional
    public void closePast() {
        visitRepository.findByStatusInAndVisitAtBefore(VisitStatus.OPEN, clock.instant()).forEach(this::close);
        visitRepository.flush();
    }

    private void close(PropertyVisit visit) {
        visit.setStatus(visit.getStatus() == VisitStatus.ACCEPTED ? VisitStatus.COMPLETED : VisitStatus.EXPIRED);
    }

    /** Reminds both sides once, during the day before the visit. */
    @Transactional
    public void remind() {
        Instant now = clock.instant();
        for (PropertyVisit visit : visitRepository.findByStatusAndRemindedFalseAndVisitAtBetween(
                VisitStatus.ACCEPTED, now, now.plus(Duration.ofDays(1)))) {
            visit.setReminded(true);
            String text = "Reminder: the visit to \"" + visit.getProperty().getTitle() + "\" is on " + time(visit) + ".";
            tell(visit.getStudent(), visit, "Upcoming visit", text);
            tell(visit.getProperty().getLandlord(), visit, "Upcoming visit", text);
        }
    }

    private void assertUsableTime(Instant time) {
        Instant now = clock.instant();
        if (time.isBefore(now.plus(SHORTEST_NOTICE))) {
            throw new BadRequestException("Choose a time at least " + SHORTEST_NOTICE.toHours() + " hours from now");
        }
        if (time.isAfter(now.plus(LONGEST_NOTICE))) {
            throw new BadRequestException("Choose a day within the next " + LONGEST_NOTICE.toDays() + " days");
        }
        LocalTime local = NepalTime.at(time).toLocalTime();
        if (local.isBefore(EARLIEST) || local.isAfter(LATEST)) {
            throw new BadRequestException("Visits are possible between 7 am and 7 pm");
        }
    }

    private void tell(User user, PropertyVisit visit, String title, String message) {
        notificationService.notifyVisit(user, title, message, visit.getId());
        emailService.sendVisitUpdate(user.getEmail(), user.getFullName(), title, message,
                user.getRole() == User.Role.LANDLORD ? "/landlord/visits" : "/student/visits");
    }

    private static String time(PropertyVisit visit) {
        return NepalTime.format(visit.getVisitAt());
    }

    private static String reason(PropertyVisit visit) {
        return visit.getLandlordNote() == null ? "" : " Note: " + visit.getLandlordNote();
    }

    private static String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private static VisitResponse toResponse(PropertyVisit visit, User viewer) {
        Property property = visit.getProperty();
        User student = visit.getStudent();
        User landlord = property.getLandlord();
        User other = viewer.getId().equals(student.getId()) ? landlord : student;
        return VisitResponse.builder()
                .id(visit.getId())
                .propertyId(property.getId())
                .propertyTitle(property.getTitle())
                .propertyAddress(property.getFullAddress())
                .propertyImage(property.getImages().stream().findFirst().map(PropertyImage::getImageUrl).orElse(null))
                .visitAt(visit.getVisitAt())
                .status(visit.getStatus().name())
                .studentNote(visit.getStudentNote())
                .landlordNote(visit.getLandlordNote())
                .studentId(student.getId())
                .studentName(student.getFullName())
                .studentImage(student.getProfileImage())
                .studentVerified(student.isVerified())
                .landlordId(landlord.getId())
                .landlordName(landlord.getFullName())
                .contactPhone(visit.getStatus() == VisitStatus.ACCEPTED ? other.getPhone() : null)
                .build();
    }
}
