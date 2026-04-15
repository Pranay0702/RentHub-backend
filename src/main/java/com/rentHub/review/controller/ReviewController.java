package com.rentHub.review.controller;

import com.rentHub.review.service.ReviewService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController @RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    @PostMapping("/property/{propertyId}")
    public ResponseEntity<?> addReview(@PathVariable Long propertyId,
                                       @RequestParam Integer rating,
                                       @RequestParam(required = false) String comment,
                                       @AuthenticationPrincipal UserDetails userDetails) {
        var review = reviewService.addReview(propertyId, rating, comment, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Review submitted", review));
    }

    @GetMapping("/property/{propertyId}")
    public ResponseEntity<?> getReviews(@PathVariable Long propertyId) {
        var reviews = reviewService.getPropertyReviews(propertyId);
        var avg = reviewService.getAverageRating(propertyId);
        return ResponseEntity.ok(ApiResponse.success("ok",
                Map.of("reviews", reviews, "averageRating", avg != null ? avg : 0)));
    }
}
