package com.rentHub.auth.repository;

import com.rentHub.auth.entity.LandlordProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface LandlordProfileRepository extends JpaRepository<LandlordProfile, UUID> {
    Optional<LandlordProfile> findByUser_Id(UUID userId);
    boolean existsByUser_Id(UUID userId);
    long countByVerificationStatus(LandlordProfile.VerificationStatus status);

    java.util.List<LandlordProfile> findByVerificationDocumentStartingWith(String prefix);
}
