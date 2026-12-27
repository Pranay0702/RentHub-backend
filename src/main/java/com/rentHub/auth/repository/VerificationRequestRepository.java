package com.rentHub.auth.repository;

import com.rentHub.auth.entity.LandlordProfile;
import com.rentHub.auth.entity.VerificationRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface VerificationRequestRepository extends JpaRepository<VerificationRequest, UUID> {
    List<VerificationRequest> findByStatusOrderBySubmittedAtDesc(LandlordProfile.VerificationStatus status);

    java.util.Optional<VerificationRequest> findFirstByUser_IdOrderBySubmittedAtDesc(UUID userId);

    long countByStatus(LandlordProfile.VerificationStatus status);

    List<VerificationRequest> findByUser_IdAndStatus(UUID userId, LandlordProfile.VerificationStatus status);

    List<VerificationRequest> findByDocumentUrlStartingWith(String prefix);
}
