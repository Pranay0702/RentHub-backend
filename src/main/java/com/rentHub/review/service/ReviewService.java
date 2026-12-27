package com.rentHub.review.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.review.dto.ReviewResponse;
import com.rentHub.review.entity.Review;
import com.rentHub.review.repository.ReviewRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final BookingRepository bookingRepository;

    @Transactional
    public ReviewResponse addReview(UUID propertyId, int rating, String comment, String email) {
        if (rating < 1 || rating > 5) throw new BadRequestException("Rating must be between 1 and 5");

        User reviewer = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        var property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));

        if (reviewRepository.findByProperty_IdAndReviewer_Id(propertyId, reviewer.getId()).isPresent()) {
            throw new BadRequestException("You have already reviewed this property");
        }

        boolean hasStay = bookingRepository.findByStudent_IdOrderByCreatedAtDesc(reviewer.getId()).stream()
                .anyMatch(b -> b.getProperty().getId().equals(propertyId)
                        && (b.getBookingStatus() == Booking.BookingStatus.CONFIRMED
                        || b.getBookingStatus() == Booking.BookingStatus.COMPLETED));

        if (!hasStay) {
            throw new BadRequestException("You can only review properties after a confirmed booking");
        }

        Review saved = reviewRepository.save(Review.builder()
                .property(property)
                .reviewer(reviewer)
                .rating(rating)
                .comment(comment)
                .build());

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getPropertyReviews(UUID propertyId) {
        return reviewRepository.findByProperty_IdOrderByCreatedAtDesc(propertyId)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Double getAverageRating(UUID propertyId) {
        return reviewRepository.averageRatingByPropertyId(propertyId);
    }

    private ReviewResponse toResponse(Review r) {
        return ReviewResponse.builder()
                .id(r.getId())
                .propertyId(r.getProperty().getId())
                .reviewerId(r.getReviewer().getId())
                .reviewerName(r.getReviewer().getFullName())
                .rating(r.getRating())
                .comment(r.getComment())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
