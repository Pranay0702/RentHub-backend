package com.rentHub.savedsearch.repository;

import com.rentHub.savedsearch.entity.SavedSearch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SavedSearchRepository extends JpaRepository<SavedSearch, UUID> {

    List<SavedSearch> findByUser_IdOrderByCreatedAtDesc(UUID userId);

    Optional<SavedSearch> findByIdAndUser_Id(UUID id, UUID userId);

    /** Searches for which at least one home has been listed since they were last checked. */
    @Query("""
            SELECT s.id FROM SavedSearch s
            WHERE s.user.active = true AND s.checkedUntil < (SELECT MAX(p.createdAt) FROM Property p WHERE p.createdAt <= :until)
            """)
    List<UUID> findIdsToCheck(@Param("until") LocalDateTime until);

    /** Returns 0 when another server has already taken this round, so nobody is told twice. */
    @Modifying
    @Query("UPDATE SavedSearch s SET s.checkedUntil = :until WHERE s.id = :id AND s.checkedUntil = :previous")
    int moveForward(@Param("id") UUID id, @Param("previous") LocalDateTime previous, @Param("until") LocalDateTime until);
}
