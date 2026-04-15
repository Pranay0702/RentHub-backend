package com.rentHub.review.service;

import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.review.entity.Review;
import com.rentHub.review.repository.ReviewRepository;
import com.rentHub.review.dto.ReviewResponse;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewService {
    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;

    @Transactional
    public ReviewResponse addReview(Long propertyId, Integer rating, String comment, String email) {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        var property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));

        if (reviewRepository.existsByPropertyIdAndReviewerId(propertyId, user.getId()))
            throw new BadRequestException("You have already reviewed this property");

        // Check if student stayed here (has an APPROVED booking for this property)
        boolean verifiedStay = bookingRepository
                .findByStudentIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .anyMatch(b -> b.getProperty().getId().equals(propertyId)
                        && b.getStatus() == Booking.BookingStatus.APPROVED);

        if (rating < 1 || rating > 5)
            throw new BadRequestException("Rating must be between 1 and 5");

        Review review = Review.builder()
                .property(property).reviewer(user)
                .rating(rating).comment(comment)
                .verifiedStay(verifiedStay)
                .build();

        return toResponse(reviewRepository.save(review));
    }

    public List<ReviewResponse> getPropertyReviews(Long propertyId) {
        return reviewRepository.findByPropertyIdOrderByCreatedAtDesc(propertyId)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    public Double getAverageRating(Long propertyId) {
        return reviewRepository.getAverageRating(propertyId);
    }

    private ReviewResponse toResponse(Review r) {
        return ReviewResponse.builder()
                .id(r.getId())
                .propertyId(r.getProperty().getId())
                .reviewerId(r.getReviewer().getId())
                .reviewerName(r.getReviewer().getFullName())
                .rating(r.getRating())
                .comment(r.getComment())
                .verifiedStay(r.isVerifiedStay())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
