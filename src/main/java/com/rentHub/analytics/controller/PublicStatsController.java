package com.rentHub.analytics.controller;

import java.util.List;
import com.rentHub.college.dto.CityResponse;
import com.rentHub.college.service.CollegeService;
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
    private final CollegeService collegeService;

    /** Real counts for the public home page. */
    @GetMapping("/api/public/stats")
    public ResponseEntity<ApiResponse<PublicStatsResponse>> stats() {
        return ResponseEntity.ok(ApiResponse.success(analyticsService.getPublicStats()));
    }

    @GetMapping("/api/public/cities")
    public ResponseEntity<ApiResponse<List<CityResponse>>> cities() {
        return ResponseEntity.ok(ApiResponse.success(collegeService.cities()));
    }
}
