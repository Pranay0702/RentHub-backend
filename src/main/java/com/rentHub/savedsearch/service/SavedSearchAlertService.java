package com.rentHub.savedsearch.service;

import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.entity.Property;
import com.rentHub.property.service.PropertySearchService;
import com.rentHub.savedsearch.entity.SavedSearch;
import com.rentHub.savedsearch.repository.SavedSearchRepository;
import com.rentHub.shared.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Announces new homes. Every home falls into exactly one checked period of a search, so it is announced once,
 * and homes that arrive together share one message.
 */
@Service
@RequiredArgsConstructor
public class SavedSearchAlertService {

    private static final int HOMES_IN_EMAIL = 5;

    private final SavedSearchRepository savedSearchRepository;
    private final SavedSearchService savedSearchService;
    private final PropertySearchService searchService;
    private final NotificationService notificationService;
    private final EmailService emailService;

    @Transactional
    public void announce(UUID searchId, LocalDateTime until) {
        SavedSearch search = savedSearchRepository.findById(searchId).orElse(null);
        if (search == null || !search.getCheckedUntil().isBefore(until)
                || savedSearchRepository.moveForward(searchId, search.getCheckedUntil(), until) == 0) {
            return;
        }
        var homes = searchService.findListedBetween(
                savedSearchService.toCriteria(search), search.getCheckedUntil(), until, HOMES_IN_EMAIL);
        if (homes.isEmpty()) return;

        notificationService.notifyNewMatches(search.getUser(), search.getName(), homes.getTotalElements(), searchId);
        if (search.isEmailAlerts()) {
            emailService.sendNewMatches(search.getUser().getEmail(), search.getUser().getFullName(), search.getName(),
                    homes.getTotalElements(), homes.map(SavedSearchAlertService::toLine).getContent());
        }
    }

    private static EmailService.Home toLine(Property home) {
        return new EmailService.Home(home.getId(), home.getTitle(), home.getCity(), home.getRentAmount());
    }
}
