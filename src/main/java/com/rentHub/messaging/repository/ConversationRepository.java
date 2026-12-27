package com.rentHub.messaging.repository;

import com.rentHub.messaging.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    Optional<Conversation> findFirstByStudent_IdAndLandlord_IdAndProperty_Id(
            UUID studentId, UUID landlordId, UUID propertyId);

    @Query("""
            SELECT c FROM Conversation c
            WHERE c.property IS NULL
              AND ((c.student.id = :a AND c.landlord.id = :b) OR (c.student.id = :b AND c.landlord.id = :a))
            ORDER BY c.createdAt
            """)
    List<Conversation> findDirect(@Param("a") UUID a, @Param("b") UUID b);

    @Query("""
            SELECT c FROM Conversation c
            WHERE c.student.id = :userId OR c.landlord.id = :userId
            """)
    List<Conversation> findAllForUser(@Param("userId") UUID userId);

    long countByLandlord_IdAndPropertyIsNotNull(UUID landlordId);
}
