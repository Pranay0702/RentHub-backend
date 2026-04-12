package com.rentHub.messaging.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SendMessageRequest {
    @NotNull(message = "Receiver ID is required")
    private Long receiverId;

    @NotNull(message = "Property ID is required")
    private Long propertyId;

    @NotBlank(message = "Message content is required")
    private String content;
}
