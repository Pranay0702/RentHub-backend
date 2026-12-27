package com.rentHub.messaging.repository;

import com.rentHub.messaging.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MessageRepository extends JpaRepository<Message, UUID> {

    List<Message> findByConversation_IdOrderBySentAtAsc(UUID conversationId);

    Optional<Message> findFirstByConversation_IdOrderBySentAtDesc(UUID conversationId);

    long countByConversation_IdAndReadFalseAndSender_IdNot(UUID conversationId, UUID userId);

    long countByConversation_IdAndSender_Id(UUID conversationId, UUID senderId);

    @Query("""
            SELECT COUNT(m) FROM Message m
            WHERE m.read = false AND m.sender.id <> :userId
              AND (m.conversation.student.id = :userId OR m.conversation.landlord.id = :userId)
            """)
    long countUnreadForUser(@Param("userId") UUID userId);

    @Modifying
    @Query("""
            UPDATE Message m SET m.read = true
            WHERE m.conversation.id = :conversationId AND m.sender.id <> :userId AND m.read = false
            """)
    void markRead(@Param("conversationId") UUID conversationId, @Param("userId") UUID userId);
}
