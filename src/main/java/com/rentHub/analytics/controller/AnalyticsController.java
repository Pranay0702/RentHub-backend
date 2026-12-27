package com.rentHub.analytics.controller;

import com.rentHub.analytics.dto.LandlordAnalyticsResponse;
import com.rentHub.analytics.dto.StudentAnalyticsResponse;
import com.rentHub.analytics.service.AnalyticsService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @PreAuthorize("hasRole('LANDLORD')")
    @GetMapping("/landlord")
    public ResponseEntity<ApiResponse<LandlordAnalyticsResponse>> landlord(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.getLandlordAnalytics(userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/student")
    public ResponseEntity<ApiResponse<StudentAnalyticsResponse>> student(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.getStudentAnalytics(userDetails.getUsername())));
    }
}
