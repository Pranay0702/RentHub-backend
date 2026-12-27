package com.rentHub.review.controller;

import com.rentHub.review.dto.ReviewRequest;
import com.rentHub.review.service.ReviewService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping
    public ResponseEntity<?> addReview(
            @Valid @RequestBody ReviewRequest body,
            @AuthenticationPrincipal UserDetails userDetails) {
        var review = reviewService.addReview(body.getPropertyId(), body.getRating(), body.getComment(),
                userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Review submitted", review));
    }

    @GetMapping("/property/{propertyId}")
    public ResponseEntity<?> getReviews(@PathVariable UUID propertyId) {
        var reviews = reviewService.getPropertyReviews(propertyId);
        var avg = reviewService.getAverageRating(propertyId);
        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "reviews", reviews,
                "averageRating", avg != null ? avg : 0)));
    }
}
