package com.rentHub.analytics.controller;

import com.rentHub.analytics.dto.PublicStatsResponse;
import com.rentHub.analytics.service.AnalyticsService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PublicStatsController {

    private final AnalyticsService analyticsService;

    /** Real counts for the public home page. */
    @GetMapping("/api/public/stats")
    public ResponseEntity<ApiResponse<PublicStatsResponse>> stats() {
        return ResponseEntity.ok(ApiResponse.success(analyticsService.getPublicStats()));
    }
}
