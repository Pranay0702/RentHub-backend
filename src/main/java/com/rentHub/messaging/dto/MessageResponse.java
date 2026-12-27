package com.rentHub.messaging.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class MessageResponse {
    private UUID id;
    private UUID conversationId;
    private UUID senderId;
    private String senderName;
    private UUID receiverId;
    private String receiverName;
    private UUID propertyId;
    private String propertyTitle;
    private String content;
    private String message;
    private boolean read;
    private LocalDateTime sentAt;
}
