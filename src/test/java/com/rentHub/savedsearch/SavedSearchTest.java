package com.rentHub.savedsearch;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.dto.PropertySearchCriteria;
import com.rentHub.property.entity.Property;
import com.rentHub.property.service.PropertySearchService;
import com.rentHub.savedsearch.dto.SavedSearchRequest;
import com.rentHub.savedsearch.entity.SavedSearch;
import com.rentHub.savedsearch.repository.SavedSearchRepository;
import com.rentHub.savedsearch.service.SavedSearchAlertService;
import com.rentHub.savedsearch.service.SavedSearchService;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SavedSearchTest {

    private static final LocalDateTime BEFORE = LocalDateTime.of(2027, 1, 1, 10, 0);
    private static final LocalDateTime NOW = BEFORE.plusMinutes(10);

    @Mock SavedSearchRepository repository;
    @Mock UserRepository userRepository;
    @Mock PropertySearchService searchService;
    @Mock NotificationService notificationService;
    @Mock EmailService emailService;

    private SavedSearchService service;
    private SavedSearchAlertService alerts;
    private User student;

    @BeforeEach
    void setUp() {
        service = new SavedSearchService(repository, userRepository, searchService,
                new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES));
        alerts = new SavedSearchAlertService(repository, service, searchService, notificationService, emailService);
        student = User.builder().id(UUID.randomUUID()).email("s@t.com").fullName("S").build();
        when(userRepository.getByEmail("s@t.com")).thenReturn(student);
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static SavedSearchRequest request(String city, String maxPrice) {
        var filters = new PropertySearchCriteria();
        filters.setCity(city);
        if (maxPrice != null) filters.setMaxPrice(new BigDecimal(maxPrice));
        var request = new SavedSearchRequest();
        request.setName(" My search ");
        request.setFilters(filters);
        return request;
    }

    private SavedSearch saved(boolean emailAlerts) {
        var search = SavedSearch.builder().id(UUID.randomUUID()).user(student).name("Flats").emailAlerts(emailAlerts)
                .filters(Map.of("city", "Pokhara", "maxPrice", 9000)).checkedUntil(BEFORE).build();
        when(repository.findById(search.getId())).thenReturn(Optional.of(search));
        when(repository.findByUser_IdOrderByCreatedAtDesc(student.getId())).thenReturn(List.of(search));
        return search;
    }

    @Test
    void save_keepsOnlyFilledInFilters() {
        var response = service.save(request("Pokhara", "9000"), "s@t.com");
        assertEquals("My search", response.getName());
        assertEquals(List.of("city", "maxPrice"), response.getFilters().keySet().stream().sorted().toList());
        assertTrue(response.isEmailAlerts());
    }

    @Test
    void save_emptyRepeatedOrTooMany_isRefused() {
        assertThrows(BadRequestException.class, () -> service.save(request(" ", null), "s@t.com"));
        saved(true);
        assertThrows(BadRequestException.class, () -> service.save(request("Pokhara", "9000"), "s@t.com"));
        var search = saved(true);
        when(repository.findByUser_IdOrderByCreatedAtDesc(student.getId()))
                .thenReturn(Collections.nCopies(10, search));
        assertThrows(BadRequestException.class, () -> service.save(request("Kathmandu", null), "s@t.com"));
    }

    @Test
    void somebodyElsesSearch_isNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> service.delete(UUID.randomUUID(), "s@t.com"));
    }

    private void newHomes(int count) {
        var homes = Collections.nCopies(count,
                Property.builder().id(UUID.randomUUID()).title("Flat").rentAmount(BigDecimal.TEN).build());
        Page<Property> page = new PageImpl<>(homes);
        when(searchService.findListedBetween(any(), eq(BEFORE), eq(NOW), anyInt())).thenReturn(page);
    }

    @Test
    void alert_tellsTheStudentInOneMessage() {
        var search = saved(true);
        newHomes(2);
        when(repository.moveForward(search.getId(), BEFORE, NOW)).thenReturn(1);
        alerts.announce(search.getId(), NOW);
        verify(notificationService, times(1)).notifyNewMatches(student, "Flats", 2, search.getId());
        verify(emailService, times(1)).sendNewMatches(eq("s@t.com"), any(), any(), eq(2L), anyList());
    }

    @Test
    void alert_emailSwitchedOff_sendsOnlyTheNotification() {
        var search = saved(false);
        newHomes(1);
        when(repository.moveForward(search.getId(), BEFORE, NOW)).thenReturn(1);
        alerts.announce(search.getId(), NOW);
        verify(notificationService).notifyNewMatches(any(), any(), eq(1L), any());
        verifyNoInteractions(emailService);
    }

    @Test
    void alert_nothingNewOrAlreadyTaken_isSilent() {
        var search = saved(true);
        newHomes(0);
        when(repository.moveForward(search.getId(), BEFORE, NOW)).thenReturn(1);
        alerts.announce(search.getId(), NOW);
        newHomes(3);
        when(repository.moveForward(search.getId(), BEFORE, NOW)).thenReturn(0); // another server was faster
        alerts.announce(search.getId(), NOW);
        verifyNoInteractions(notificationService, emailService);
    }
}
