package com.rentHub.savedsearch.service;

import com.rentHub.savedsearch.repository.SavedSearchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class SavedSearchAlertJob {

    private final SavedSearchRepository savedSearchRepository;
    private final SavedSearchAlertService alertService;

    /** Gives a landlord time to finish adding photos before students are told about the home. */
    @Value("${app.alerts.wait}")
    private Duration wait;

    @Scheduled(initialDelayString = "${app.alerts.interval}", fixedDelayString = "${app.alerts.interval}")
    public void announceNewHomes() {
        LocalDateTime until = LocalDateTime.now().minus(wait);
        for (var id : savedSearchRepository.findIdsToCheck(until)) {
            try {
                alertService.announce(id, until);
            } catch (RuntimeException ex) {
                log.warn("Saved search {} could not be checked: {}", id, ex.getMessage()); // the others still get their turn
            }
        }
    }
}
