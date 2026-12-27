package com.rentHub.visit;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import com.rentHub.shared.service.EmailService;
import com.rentHub.visit.dto.VisitRequest;
import com.rentHub.visit.dto.VisitResponse;
import com.rentHub.visit.dto.VisitUpdateRequest;
import com.rentHub.visit.entity.PropertyVisit;
import com.rentHub.visit.entity.VisitStatus;
import com.rentHub.visit.repository.PropertyVisitRepository;
import com.rentHub.visit.service.VisitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VisitServiceTest {

    /** Monday 4 January 2027, 10:00 in Nepal. */
    private static final Instant NOW = nepal("2027-01-04T10:00");
    private static final Instant TOMORROW = nepal("2027-01-05T15:00");

    @Mock PropertyVisitRepository repository;
    @Mock PropertyRepository propertyRepository;
    @Mock UserRepository userRepository;
    @Mock NotificationService notifications;
    @Mock EmailService emailService;

    private VisitService service;
    private User student;
    private User landlord;
    private Property home;

    private static Instant nepal(String localTime) {
        return OffsetDateTime.parse(localTime + "+05:45").toInstant();
    }

    @BeforeEach
    void setUp() {
        service = new VisitService(repository, propertyRepository, userRepository, notifications, emailService,
                Clock.fixed(NOW, ZoneOffset.UTC));
        student = User.builder().id(UUID.randomUUID()).email("s@t.com").fullName("Student").phone("981")
                .role(User.Role.STUDENT).build();
        landlord = User.builder().id(UUID.randomUUID()).email("l@t.com").fullName("Landlord").phone("982")
                .role(User.Role.LANDLORD).build();
        home = Property.builder().id(UUID.randomUUID()).title("Flat").landlord(landlord).build();
        when(userRepository.getByEmail("s@t.com")).thenReturn(student);
        when(propertyRepository.findById(home.getId())).thenReturn(Optional.of(home));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private VisitResponse request(Instant time) {
        var request = new VisitRequest();
        request.setPropertyId(home.getId());
        request.setVisitAt(time);
        return service.request(request, "s@t.com");
    }

    private PropertyVisit visit(VisitStatus status, Instant time) {
        var visit = PropertyVisit.builder().id(UUID.randomUUID()).property(home).student(student)
                .status(status).visitAt(time).build();
        when(repository.findByIdWithLock(visit.getId())).thenReturn(Optional.of(visit));
        return visit;
    }

    private VisitResponse update(PropertyVisit visit, VisitStatus status, Instant time, String email) {
        var request = new VisitUpdateRequest();
        request.setStatus(status);
        request.setVisitAt(time);
        return service.update(visit.getId(), request, email);
    }

    @Test
    void request_tellsTheLandlordInNepalTime() {
        VisitResponse response = request(TOMORROW);
        assertEquals("REQUESTED", response.getStatus());
        assertNull(response.getContactPhone());
        verify(notifications).notifyVisit(eq(landlord), any(), contains("Tue 5 Jan, 3:00 PM"), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-01-04T11:00", "2027-01-03T12:00", "2027-01-05T06:59", "2027-01-05T19:30", "2027-04-01T12:00"})
    void request_unusableTime_isRefused(String time) {
        assertThrows(BadRequestException.class, () -> request(nepal(time)));
        verify(repository, never()).save(any());
    }

    @Test
    void request_secondVisitOrUnavailableHome_isRefused() {
        when(repository.existsByProperty_IdAndStudent_IdAndStatusInAndVisitAtAfter(any(), any(), any(), any())).thenReturn(true);
        assertThrows(BadRequestException.class, () -> request(TOMORROW));
        home.setAvailabilityStatus(Property.AvailabilityStatus.OCCUPIED);
        assertThrows(BadRequestException.class, () -> request(TOMORROW));
        home.setActive(false);
        assertThrows(ResourceNotFoundException.class, () -> request(TOMORROW));
    }

    @Test
    void accept_sharesPhoneNumbers() {
        var visit = visit(VisitStatus.REQUESTED, TOMORROW);
        assertEquals("981", update(visit, VisitStatus.ACCEPTED, null, "l@t.com").getContactPhone());
        assertEquals(VisitStatus.ACCEPTED, visit.getStatus());
    }

    @Test
    void anotherTime_isDecidedByTheStudent() {
        var visit = visit(VisitStatus.REQUESTED, TOMORROW);
        Instant other = nepal("2027-01-06T09:00");
        update(visit, VisitStatus.PROPOSED, other, "l@t.com");
        assertEquals(other, visit.getVisitAt());
        assertThrows(BadRequestException.class, () -> update(visit, VisitStatus.ACCEPTED, null, "l@t.com"));
        assertEquals("982", update(visit, VisitStatus.ACCEPTED, null, "s@t.com").getContactPhone());
    }

    @Test
    void student_cannotAcceptDeclineOrMoveTheirOwnRequest() {
        var visit = visit(VisitStatus.REQUESTED, TOMORROW);
        for (var status : List.of(VisitStatus.ACCEPTED, VisitStatus.DECLINED, VisitStatus.PROPOSED, VisitStatus.COMPLETED)) {
            assertThrows(BadRequestException.class, () -> update(visit, status, nepal("2027-01-06T09:00"), "s@t.com"));
        }
        assertEquals("CANCELLED", update(visit, VisitStatus.CANCELLED, null, "s@t.com").getStatus());
        assertThrows(BadRequestException.class, () -> update(visit, VisitStatus.ACCEPTED, null, "l@t.com"));
    }

    @Test
    void stranger_cannotTouchAVisit() {
        var visit = visit(VisitStatus.REQUESTED, TOMORROW);
        assertThrows(UnauthorizedException.class, () -> update(visit, VisitStatus.CANCELLED, null, "x@t.com"));
    }

    @Test
    void passedVisit_canOnlyBeMoved() {
        var visit = visit(VisitStatus.REQUESTED, NOW.minusSeconds(60));
        assertThrows(BadRequestException.class, () -> update(visit, VisitStatus.ACCEPTED, null, "l@t.com"));
        assertEquals("PROPOSED", update(visit, VisitStatus.PROPOSED, TOMORROW, "l@t.com").getStatus());
    }

    @Test
    void closePast_completesAcceptedAndExpiresTheRest() {
        var accepted = visit(VisitStatus.ACCEPTED, NOW.minusSeconds(60));
        var waiting = visit(VisitStatus.PROPOSED, NOW.minusSeconds(60));
        when(repository.findByStatusInAndVisitAtBefore(VisitStatus.OPEN, NOW)).thenReturn(List.of(accepted, waiting));
        service.closePast();
        assertEquals(VisitStatus.COMPLETED, accepted.getStatus());
        assertEquals(VisitStatus.EXPIRED, waiting.getStatus());
    }

    @Test
    void remind_tellsBothSidesOnce() {
        var visit = visit(VisitStatus.ACCEPTED, NOW.plusSeconds(3600));
        when(repository.findByStatusAndRemindedFalseAndVisitAtBetween(eq(VisitStatus.ACCEPTED), eq(NOW), any()))
                .thenReturn(List.of(visit));
        service.remind();
        assertTrue(visit.isReminded());
        verify(notifications).notifyVisit(eq(student), any(), any(), any());
        verify(notifications).notifyVisit(eq(landlord), any(), any(), any());
    }

    @Test
    void removedListing_cancelsOpenVisits() {
        var visit = visit(VisitStatus.ACCEPTED, TOMORROW);
        when(repository.findByProperty_IdAndStatusIn(home.getId(), VisitStatus.OPEN)).thenReturn(List.of(visit));
        service.cancelAllFor(home);
        assertEquals(VisitStatus.CANCELLED, visit.getStatus());
        verify(notifications).notifyVisit(eq(student), any(), contains("no longer listed"), any());
    }
}
