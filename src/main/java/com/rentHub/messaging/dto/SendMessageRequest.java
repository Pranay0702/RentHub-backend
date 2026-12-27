package com.rentHub.messaging.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class SendMessageRequest {
    /** Optional: the listing the message is about. */
    private UUID propertyId;
    @NotNull private UUID receiverId;
    @Size(max = 2000)
    private String content;
    @Size(max = 2000)
    private String message;

    public String resolvedText() {
        if (content != null && !content.isBlank()) return content;
        return message;
    }
}
