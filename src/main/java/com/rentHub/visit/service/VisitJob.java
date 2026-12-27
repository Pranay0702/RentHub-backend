package com.rentHub.visit.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class VisitJob {

    private final VisitService visitService;

    @Scheduled(initialDelay = 45_000, fixedDelay = 600_000)
    public void keepUpToDate() {
        visitService.closePast();
        visitService.remind();
    }
}
