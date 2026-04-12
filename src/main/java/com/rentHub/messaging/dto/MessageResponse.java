package com.rentHub.messaging.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class MessageResponse {
    private Long id;
    private Long senderId;
    private String senderName;
    private Long receiverId;
    private String receiverName;
    private Long propertyId;
    private String propertyTitle;
    private String content;

    // Fix: Jackson strips 'is' prefix -> 'isRead' would become 'read' in JSON
    @JsonProperty("isRead")
    private boolean isRead;

    private LocalDateTime sentAt;
}
