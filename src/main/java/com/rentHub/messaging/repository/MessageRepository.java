package com.rentHub.messaging.repository;

import com.rentHub.messaging.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    // Get conversation between two users about a property
    @Query("""
        SELECT m FROM Message m
        WHERE m.property.id = :propertyId
          AND ((m.sender.id = :userId1 AND m.receiver.id = :userId2)
               OR (m.sender.id = :userId2 AND m.receiver.id = :userId1))
        ORDER BY m.sentAt ASC
        """)
    List<Message> findConversation(
            @Param("propertyId") Long propertyId,
            @Param("userId1") Long userId1,
            @Param("userId2") Long userId2);

    // Get all conversations for a user (latest message per conversation)
    @Query("""
        SELECT m FROM Message m
        WHERE (m.sender.id = :userId OR m.receiver.id = :userId)
        ORDER BY m.sentAt DESC
        """)
    List<Message> findAllForUser(@Param("userId") Long userId);

    long countByReceiverIdAndIsReadFalse(Long receiverId);

    // Count messages sent by one user to another about a specific property
    long countBySenderIdAndReceiverIdAndPropertyId(Long senderId, Long receiverId, Long propertyId);

    // Check if landlord has ever replied in this conversation (property + two users)
    @Query("""
        SELECT COUNT(m) FROM Message m
        WHERE m.property.id = :propertyId
          AND m.sender.id = :landlordId
          AND m.receiver.id = :studentId
        """)
    long countLandlordReplies(@Param("propertyId") Long propertyId,
                              @Param("landlordId") Long landlordId,
                              @Param("studentId") Long studentId);
}
