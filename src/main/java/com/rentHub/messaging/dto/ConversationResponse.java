package com.rentHub.messaging.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class ConversationResponse {
    private UUID id;
    private UUID propertyId;
    private String propertyTitle;
    private String propertyImage;
    private UUID studentId;
    private String studentName;
    private UUID landlordId;
    private String landlordName;
    private UUID otherUserId;
    private String otherUserName;
    private String otherUserImage;
    private MessageResponse lastMessage;
    private long unreadCount;
    private LocalDateTime createdAt;
}
