package com.rentHub.roommate.repository;

import com.rentHub.roommate.entity.RoommateProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RoommateProfileRepository extends JpaRepository<RoommateProfile, UUID> {

    Optional<RoommateProfile> findByUser_Id(UUID userId);

    List<RoommateProfile> findByActiveTrueAndPreferredCityIgnoreCaseAndUser_IdNot(
            String city, UUID excludeUserId);

    List<RoommateProfile> findByActiveTrueAndUser_IdNot(UUID excludeUserId);
}
