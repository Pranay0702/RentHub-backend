package com.rentHub.review.repository;

import com.rentHub.review.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByPropertyIdOrderByCreatedAtDesc(Long propertyId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.property.id = :propertyId")
    Double getAverageRating(@Param("propertyId") Long propertyId);

    @Query("SELECT COUNT(r) > 0 FROM Review r WHERE r.property.id = :propertyId AND r.reviewer.id = :reviewerId")
    boolean existsByPropertyIdAndReviewerId(@Param("propertyId") Long propertyId, @Param("reviewerId") Long reviewerId);
//    boolean existsByPropertyIdAndReviewerEmail(Long propertyId, Long reviewerId);
//    boolean existsByPropertyIdAndReviewerId(Long propertyId, Long reviewerId);
}
