package com.rentHub.review.repository;

import com.rentHub.review.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReviewRepository extends JpaRepository<Review, UUID> {

    List<Review> findByProperty_IdOrderByCreatedAtDesc(UUID propertyId);

    Optional<Review> findByProperty_IdAndReviewer_Id(UUID propertyId, UUID reviewerId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.property.id = :propertyId")
    Double averageRatingByPropertyId(UUID propertyId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.property.landlord.id = :landlordId")
    Double averageRatingByLandlordId(UUID landlordId);
}
