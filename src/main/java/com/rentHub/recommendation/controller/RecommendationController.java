package com.rentHub.recommendation.controller;

import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.recommendation.service.RecommendationService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    @GetMapping("/for-me")
    public ResponseEntity<ApiResponse<List<PropertyResponse>>> forMe(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                recommendationService.recommendForUser(userDetails.getUsername())));
    }

    @GetMapping("/similar/{propertyId}")
    public ResponseEntity<ApiResponse<List<PropertyResponse>>> similar(@PathVariable UUID propertyId) {
        return ResponseEntity.ok(ApiResponse.success(recommendationService.similarProperties(propertyId)));
    }
}
