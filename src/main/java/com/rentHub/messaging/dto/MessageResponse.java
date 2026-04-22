package com.rentHub.messaging.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class MessageResponse {
    private Long id;
    private Long senderId;
    private String senderName;
    private String senderImage;
    private Long receiverId;
    private String receiverName;
    private String receiverImage;
    private Long propertyId;
    private String propertyTitle;
    private String content;
    private boolean isRead;
    private LocalDateTime sentAt;
}
